package com.qx.dmsounds.conversations

/**
 * What we extracted from one Instagram notification. Plain Kotlin (no Android types) so the
 * matching logic can be unit tested. Message text is never kept: only [contentFingerprint],
 * a hash used to tell a new message from a re-post of the same one.
 */
data class ParsedNotification(
    val packageName: String,
    val sbnKey: String,
    val postTime: Long,
    val identifiers: List<Identifier>,
    val label: String?,
    val isDirectMessage: Boolean,
    val isGroup: Boolean,
    val isGroupSummary: Boolean,
    val contentFingerprint: Int,
) {
    val identifierKeys: List<String> get() = identifiers.map { it.key }.distinct()
}
