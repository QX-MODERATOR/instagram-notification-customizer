package com.qx.dmsounds.notifications

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.qx.dmsounds.AppGraph
import com.qx.dmsounds.conversations.ChatScreenParser
import com.qx.dmsounds.conversations.MatchKeys
import com.qx.dmsounds.conversations.ScreenText

/**
 * Optional "save my messages too" mode. Android delivers only Instagram's windows to this service
 * (see accessibility_service_config.xml). When an open chat belongs to a conversation with
 * "Save messages" on, the visible messages, yours included, are merged into its encrypted archive.
 * Every other chat and screen is ignored, and no message text is ever logged.
 */
class InstagramChatReader : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private val scan = Runnable { scanNow() }

    override fun onServiceConnected() {
        AppGraph.init(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.packageName?.toString() !in NotificationParser.INSTAGRAM_PACKAGES) return
        // Coalesce the burst of events a scroll or a new message produces.
        main.removeCallbacks(scan)
        main.postDelayed(scan, 500)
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
            val title = thread.byId("header_title")?.text?.toString() ?: return

            val titleKey = MatchKeys.normalize(title)
            val rule = rules.firstOrNull { r ->
                r.displayName.trim().equals(title.trim(), ignoreCase = true) || r.matchKeys.any { MatchKeys.normalize(it) == titleKey }
            } ?: return

            val host = thread.byId("direct_thread_lazy_column_host") ?: thread
            val listRect = Rect().also(host::getBoundsInScreen)
            val excluded = listOfNotNull(thread.byId("pinned_message_container")?.let { n ->
                Rect().also(n::getBoundsInScreen).let { intArrayOf(it.left, it.top, it.right, it.bottom) }
            })

            val texts = ArrayList<ScreenText>()
            walk(thread) { node ->
                val text = node.text?.toString()
                if (!text.isNullOrBlank() && node.isVisibleToUser && node.className?.toString()?.endsWith("TextView") == true) {
                    val r = Rect().also(node::getBoundsInScreen)
                    texts += ScreenText(text, node.viewIdResourceName, r.left, r.top, r.right, r.bottom)
                }
            }

            val metrics = resources.displayMetrics
            val screen = ChatScreenParser.parse(
                title = title,
                texts = texts,
                list = intArrayOf(listRect.left, listRect.top, listRect.right, listRect.bottom),
                screenWidth = metrics.widthPixels,
                minBubbleHeight = (30 * metrics.density).toInt(),
                excluded = excluded,
            ) ?: return

            AppGraph.repository.mergeScreenMessages(rule.id, screen.messages, otherName = rule.displayName)
        } catch (e: Exception) {
            Log.w(TAG, "Chat scan failed: ${e.javaClass.simpleName}")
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

    companion object {
        private const val TAG = "InstagramChatReader"

        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = ComponentName(context, InstagramChatReader::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
