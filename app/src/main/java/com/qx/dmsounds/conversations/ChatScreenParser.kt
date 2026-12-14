package com.qx.dmsounds.conversations

/** One text node on screen, flattened from the accessibility tree (no Android types, so it's testable). */
data class ScreenText(
    val text: String,
    val viewId: String?,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val height get() = bottom - top
    val centerY get() = (top + bottom) / 2
}

/** A message bubble seen on screen. */
data class ScreenMessage(val fromMe: Boolean, val text: String)

data class ChatScreen(val title: String, val messages: List<ScreenMessage>)

/**
 * Recognises the messages of an open Instagram chat from the text nodes inside its message list.
 *
 * Calibrated on Instagram for Android (Dec 2026): the chat lives under `thread_fragment_container`,
 * its name is `header_title`, and messages are plain TextViews (no IDs) in the list hosted by
 * `direct_thread_lazy_column_host`. A bubble's side tells who sent it: right half = you.
 * Noise removed: reaction emojis and timestamps (too short to be a bubble), centred date lines,
 * the pinned-message banner, and Instagram's status labels.
 */
object ChatScreenParser {

    private val STATUS = Regex(
        """^(Seen.*|Sent.*|Delivered.*|Active.*|Typing.*|.* is typing.*|Message…|Message\.\.\.|Replied.*|You replied.*|""" +
            """.*reacted.*|Liked a message|Tap to .*|Edited|New messages?|Unsend|Pinned.*)$""",
        RegexOption.IGNORE_CASE,
    )
    private val IGNORED_IDS = listOf("timestamp", "seen", "typing", "reaction", "composer", "pinned", "header", "status")

    /**
     * @param title the chat's name (from `header_title`)
     * @param texts visible text nodes inside the chat's message list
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

        val messages = texts
            .asSequence()
            .filter { it.top >= lTop - 4 && it.bottom <= lBottom + 4 }
            .filter { n -> excluded.none { e -> n.centerY in e[1]..e[3] } }
            .filter { n -> IGNORED_IDS.none { n.viewId?.contains(it, ignoreCase = true) == true } }
            .filter { it.height >= minBubbleHeight }
            // Centred, (nearly) full-width lines are dates/times, not bubbles.
            .filter { n -> !(n.left - lLeft < width * 0.05 && lRight - n.right < width * 0.05) }
            .map { it to it.text.trim() }
            .filter { (_, t) -> t.isNotEmpty() && !STATUS.matches(t) }
            .sortedWith(compareBy({ it.first.top }, { it.first.left }))
            .map { (n, t) -> ScreenMessage(fromMe = (n.left + n.right) / 2 > screenWidth / 2, text = t) }
            .toList()

        return ChatScreen(name, messages)
    }
}
