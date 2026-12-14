package com.qx.dmsounds.notifications

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.qx.dmsounds.AppGraph
import com.qx.dmsounds.conversations.ChatScreen
import com.qx.dmsounds.conversations.ChatScreenParser
import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.MatchKeys
import com.qx.dmsounds.conversations.ScreenMessage
import com.qx.dmsounds.conversations.ScreenText
import com.qx.dmsounds.storage.MessageKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Optional "save my messages too" mode. Android delivers only Instagram's windows to this service
 * (see accessibility_service_config.xml). When an open chat belongs to a conversation with
 * "Save messages" on, the visible messages, yours included, are merged into its encrypted archive.
 * Photos, video thumbnails and shared-post previews are cropped from a screenshot of the chat and
 * stored encrypted; voice messages are saved as labelled placeholders (their audio isn't reachable).
 * Every other chat and screen is ignored, and no message content is ever logged.
 */
class InstagramChatReader : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private val scan = Runnable { scanNow() }
    private var lastScreenshotAt = 0L
    private var screenshotInFlight = false

    override fun onServiceConnected() {
        AppGraph.init(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() !in NotificationParser.INSTAGRAM_PACKAGES) return
        // Coalesce the burst of events a scroll or a new message produces.
        main.removeCallbacks(scan)
        main.postDelayed(scan, 600)
    }

    override fun onInterrupt() = Unit

    private fun scanNow() {
        val root = rootInActiveWindow ?: return
        try {
            if (root.packageName?.toString() !in NotificationParser.INSTAGRAM_PACKAGES) return
            val rules = AppGraph.repository.state.value.conversations.filter { it.enabled && it.saveMessages }
            if (rules.isEmpty()) return

            // Only the open chat: Instagram keeps the inbox underneath it in the same window.
            val thread = root.byId("thread_fragment_container") ?: return
            val title = thread.byId("header_title")?.text?.toString()
            if (title == null) {
                Log.d(TAG, "Chat open but no header_title found")
                return
            }

            val titleKey = MatchKeys.normalize(title)
            val rule = rules.firstOrNull { r ->
                r.displayName.trim().equals(title.trim(), ignoreCase = true) || r.matchKeys.any { MatchKeys.normalize(it) == titleKey }
            }
            if (rule == null) {
                Log.d(TAG, "Open chat has no rule with Save messages on (${rules.size} rules checked)")
                _lastScan.value = ReaderStatus(title, 0, 0, matched = false, time = System.currentTimeMillis())
                return
            }

            val host = thread.byId("direct_thread_lazy_column_host") ?: thread
            val listRect = Rect().also(host::getBoundsInScreen)
            val excluded = listOfNotNull(thread.byId("pinned_message_container")?.let { n ->
                Rect().also(n::getBoundsInScreen).let { intArrayOf(it.left, it.top, it.right, it.bottom) }
            })

            val nodes = ArrayList<ScreenText>()
            walk(thread) { node ->
                if (!node.isVisibleToUser) return@walk
                val cls = node.className?.toString()
                val r = Rect().also(node::getBoundsInScreen)
                val text = node.text?.toString()
                val desc = node.contentDescription?.toString()
                if (!text.isNullOrBlank() && cls?.endsWith("TextView") == true) {
                    nodes += ScreenText(text, node.viewIdResourceName, r.left, r.top, r.right, r.bottom, className = cls)
                } else if (!desc.isNullOrBlank() && text.isNullOrBlank()) {
                    nodes += ScreenText("", node.viewIdResourceName, r.left, r.top, r.right, r.bottom, description = desc, className = cls)
                }
            }

            val metrics = resources.displayMetrics
            val screen = ChatScreenParser.parse(
                title = title,
                texts = nodes,
                list = intArrayOf(listRect.left, listRect.top, listRect.right, listRect.bottom),
                screenWidth = metrics.widthPixels,
                minBubbleHeight = (30 * metrics.density).toInt(),
                excluded = excluded,
            ) ?: return

            // Media cut off at the list's edge would be captured half: leave it until it's fully on screen.
            val usable = screen.messages.filter { m ->
                val b = m.bounds ?: return@filter true
                b[1] >= listRect.top && b[3] <= listRect.bottom && b[0] >= listRect.left && b[2] <= listRect.right
            }
            val visible = screen.copy(messages = usable)
            if (Build.VERSION.SDK_INT >= 30 && usable.any { it.bounds != null && it.kind in PICTURE_KINDS }) {
                captureAndSave(rule, visible)
            } else {
                save(rule, visible)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Chat scan failed: ${e.javaClass.simpleName}")
        }
    }

    private fun save(rule: Conversation, screen: ChatScreen) {
        AppGraph.repository.mergeScreenMessages(rule.id, screen.messages, otherName = rule.displayName)
        val mine = screen.messages.count { it.fromMe }
        val media = screen.messages.count { it.kind != MessageKind.TEXT }
        val pictures = screen.messages.count { it.media != null }
        Log.d(TAG, "Read ${screen.messages.size} visible messages ($mine mine, $media media, $pictures pictures)")
        _lastScan.value = ReaderStatus(screen.title, screen.messages.size, media, matched = true, time = System.currentTimeMillis())
    }

    /** One screenshot per scan (Android limits how often), cropped to each media bubble. */
    private fun captureAndSave(rule: Conversation, screen: ChatScreen) {
        if (Build.VERSION.SDK_INT < 30) return save(rule, screen)
        val wait = MIN_SCREENSHOT_INTERVAL_MS - (SystemClock.elapsedRealtime() - lastScreenshotAt)
        if (screenshotInFlight || wait > 0) {
            main.removeCallbacks(scan)
            main.postDelayed(scan, wait.coerceAtLeast(300))
            return
        }
        screenshotInFlight = true
        lastScreenshotAt = SystemClock.elapsedRealtime()
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                screenshotInFlight = false
                val buffer = result.hardwareBuffer
                val shot = try {
                    Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)?.copy(Bitmap.Config.ARGB_8888, false)
                } finally {
                    buffer.close()
                }
                if (shot == null) {
                    save(rule, screen)
                    return
                }
                try {
                    save(rule, screen.copy(messages = screen.messages.map { m -> attachPicture(rule, m, shot) }))
                } finally {
                    shot.recycle()
                }
            }

            override fun onFailure(errorCode: Int) {
                screenshotInFlight = false
                Log.d(TAG, "Screenshot failed ($errorCode); saving placeholders only")
                save(rule, screen)
            }
        })
    }

    /** Crops the bubble, names it by its image hash (so it's stored once), and saves it encrypted. */
    private fun attachPicture(rule: Conversation, m: ScreenMessage, shot: Bitmap): ScreenMessage {
        val b = m.bounds ?: return m
        if (m.kind !in PICTURE_KINDS) return m
        val rect = Rect(b[0], b[1], b[2], b[3])
        if (!rect.intersect(0, 0, shot.width, shot.height) || rect.width() < 8 || rect.height() < 8) return m
        val crop = Bitmap.createBitmap(shot, rect.left, rect.top, rect.width(), rect.height())
        try {
            // A blank capture means Instagram protected the content (e.g. view-once): keep no picture.
            if (isBlank(crop)) return m
            val name = "${rule.id}_${averageHash(crop)}"
            val vault = AppGraph.media
            if (!vault.exists(name) && !vault.save(name, crop)) return m
            return m.copy(media = name)
        } finally {
            if (crop !== shot) crop.recycle()
        }
    }

    private fun AccessibilityNodeInfo.byId(id: String): AccessibilityNodeInfo? =
        findAccessibilityNodeInfosByViewId("${packageName ?: "com.instagram.android"}:id/$id").firstOrNull()

    private fun walk(node: AccessibilityNodeInfo, depth: Int = 0, visit: (AccessibilityNodeInfo) -> Unit) {
        if (depth > 60) return
        visit(node)
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            walk(child, depth + 1, visit)
        }
    }

    /** What the reader last did, shown in the app so the user can see it working. */
    data class ReaderStatus(val chatTitle: String, val messagesRead: Int, val mediaRead: Int, val matched: Boolean, val time: Long)

    companion object {
        private const val TAG = "InstagramChatReader"
        private const val MIN_SCREENSHOT_INTERVAL_MS = 1_500L
        private val PICTURE_KINDS = setOf(
            MessageKind.PHOTO, MessageKind.VIDEO, MessageKind.REEL, MessageKind.POST, MessageKind.STICKER, MessageKind.MEDIA,
        )

        private val _lastScan = MutableStateFlow<ReaderStatus?>(null)
        val lastScan: StateFlow<ReaderStatus?> = _lastScan

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = ComponentName(context, InstagramChatReader::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        /** 64-bit average hash: the same picture at the same size gives the same name. */
        fun averageHash(bitmap: Bitmap): String {
            val small = Bitmap.createScaledBitmap(bitmap, 8, 8, true)
            val lum = IntArray(64) { i ->
                val c = small.getPixel(i % 8, i / 8)
                (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
            }
            if (small !== bitmap) small.recycle()
            val avg = lum.average()
            var bits = 0L
            lum.forEachIndexed { i, v -> if (v >= avg) bits = bits or (1L shl i) }
            return java.lang.Long.toHexString(bits)
        }

        /** True if the image is (nearly) one flat colour, e.g. a protected (black) capture. */
        fun isBlank(bitmap: Bitmap): Boolean {
            val small = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
            var min = 255
            var max = 0
            for (y in 0 until 16) for (x in 0 until 16) {
                val c = small.getPixel(x, y)
                val l = (Color.red(c) + Color.green(c) + Color.blue(c)) / 3
                if (l < min) min = l
                if (l > max) max = l
            }
            if (small !== bitmap) small.recycle()
            return max - min < 12
        }
    }
}
