package com.qx.dmsounds.conversations

import com.qx.dmsounds.storage.MessageKind

/** One node on screen, flattened from the accessibility tree (no Android types, so it's testable). */
data class ScreenText(
    val text: String,
    val viewId: String?,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    /** Accessibility label of a non-text node (e.g. "Photo", "Voice message, 0:12"); null for text. */
    val description: String? = null,
    val className: String? = null,
) {
    val height get() = bottom - top
    val width get() = right - left
    val centerY get() = (top + bottom) / 2
    val isText get() = description == null
}

/** A message bubble seen on screen. [bounds] is set for media, to crop its picture from a screenshot. */
data class ScreenMessage(
    val fromMe: Boolean,
    val text: String,
    val kind: MessageKind = MessageKind.TEXT,
    val bounds: IntArray? = null,
    /** Name of the captured picture in the media vault, once saved. */
    val media: String? = null,
) {
    override fun equals(other: Any?) =
        other is ScreenMessage && other.fromMe == fromMe && other.text == text && other.kind == kind &&
            other.bounds.contentEqualsNullable(bounds) && other.media == media

    override fun hashCode() = listOf(fromMe, text, kind, bounds?.toList(), media).hashCode()

    private fun IntArray?.contentEqualsNullable(o: IntArray?) = if (this == null) o == null else o != null && contentEquals(o)
}

data class ChatScreen(val title: String, val messages: List<ScreenMessage>)

/**
 * Recognises the messages of an open Instagram chat from the nodes inside its message list.
 *
 * Calibrated on Instagram for Android (Dec 2026): the chat lives under `thread_fragment_container`,
 * its name is `header_title`, and messages are plain TextViews (no IDs) in the list hosted by
 * `direct_thread_lazy_column_host`. A bubble's side tells who sent it: right half = you.
 * Noise removed: reaction emojis and timestamps (too short to be a bubble), centred date lines,
 * the pinned-message banner, and Instagram's status labels.
 *
 * Media bubbles are recognised from their accessibility label (photo, video, voice, reel…).
 * View-once and disappearing media are skipped on purpose: the sender chose not to let them be kept.
 */
object ChatScreenParser {

    private val STATUS = Regex(
        """^(Seen.*|Sent.*|Delivered.*|Active.*|Typing.*|.* is typing.*|Message…|Message\.\.\.|Replied.*|You replied.*|""" +
            """.*reacted.*|Liked a message|Tap to .*|Edited|New messages?|Unsend|Pinned.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val IGNORED_IDS = listOf("timestamp", "seen", "typing", "reaction", "composer", "pinned", "header", "status", "avatar")
    private val PRIVATE_MEDIA = Regex("""view once|disappear|replay|vanish""", RegexOption.IGNORE_CASE)

    /** Classifies a media node by its accessibility label, or null if it isn't message media. */
    fun mediaKind(description: String): MessageKind? {
        val d = description.lowercase()
        return when {
            PRIVATE_MEDIA.containsMatchIn(d) -> null
            "voice" in d || "audio" in d -> MessageKind.VOICE
            "reel" in d || "clip" in d -> MessageKind.REEL
            "video" in d -> MessageKind.VIDEO
            "sticker" in d || "gif" in d -> MessageKind.STICKER
            "post" in d -> MessageKind.POST
            "photo" in d || "image" in d || "picture" in d -> MessageKind.PHOTO
            "link" in d -> MessageKind.LINK
            else -> null
        }
    }

    /**
     * @param title the chat's name (from `header_title`)
     * @param texts visible nodes inside the chat (text nodes, plus labelled non-text nodes)
     * @param list bounds of the message list [left, top, right, bottom]
     * @param minBubbleHeight in px; shorter nodes are reactions or timestamps (≈30dp)
     * @param excluded areas to ignore, e.g. the pinned-message banner
     */
    fun parse(
        title: String?,
        texts: List<ScreenText>,
        list: IntArray,
        screenWidth: Int,
        minBubbleHeight: Int,
        excluded: List<IntArray> = emptyList(),
    ): ChatScreen? {
        val name = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val (lLeft, lTop, lRight, lBottom) = list.toList()
        val width = (lRight - lLeft).coerceAtLeast(1)

        val candidates = texts
            .asSequence()
            .filter { it.top >= lTop - 4 && it.bottom <= lBottom + 4 }
            .filter { n -> excluded.none { e -> n.centerY in e[1]..e[3] } }
            .filter { n -> IGNORED_IDS.none { n.viewId?.contains(it, ignoreCase = true) == true } }
            .toList()

        // Media first, so a text label drawn on top of a media bubble isn't also taken as a message.
        val media = candidates
            .filter { !it.isText }
            .mapNotNull { n -> mediaKind(n.description!!)?.let { n to it } }
            .filter { (n, _) -> n.height >= minBubbleHeight && n.width >= minBubbleHeight }
            .distinctBy { (n, _) -> listOf(n.left, n.top, n.right, n.bottom) }
        val mediaRects = media.map { it.first }

        val textMessages = candidates
            .filter { it.isText && it.height >= minBubbleHeight }
            // Centred, (nearly) full-width lines are dates/times, not bubbles.
            .filter { n -> !(n.left - lLeft < width * 0.05 && lRight - n.right < width * 0.05) }
            .filter { n -> mediaRects.none { m -> n.left >= m.left && n.right <= m.right && n.top >= m.top && n.bottom <= m.bottom } }
            .map { it to it.text.trim() }
            .filter { (_, t) -> t.isNotEmpty() && !STATUS.matches(t) }
            .map { (n, t) -> n to ScreenMessage(fromMe = isMine(n, screenWidth), text = t) }

        val mediaMessages = media.map { (n, kind) ->
            n to ScreenMessage(
                fromMe = isMine(n, screenWidth),
                text = "${kind.emoji} ${kind.label}" + durationOf(n.description!!)?.let { " · $it" }.orEmpty(),
                kind = kind,
                bounds = intArrayOf(n.left, n.top, n.right, n.bottom),
            )
        }

        val messages = (textMessages + mediaMessages)
            .sortedWith(compareBy({ it.first.top }, { it.first.left }))
            .map { it.second }
        return ChatScreen(name, messages)
    }

    private fun isMine(n: ScreenText, screenWidth: Int) = (n.left + n.right) / 2 > screenWidth / 2

    private val DURATION = Regex("""\b(\d{1,2}:\d{2})\b""")
    private fun durationOf(description: String) = DURATION.find(description)?.groupValues?.get(1)
}
