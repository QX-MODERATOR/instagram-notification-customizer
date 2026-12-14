package com.qx.dmsounds.conversations

import com.qx.dmsounds.storage.AppData
import com.qx.dmsounds.storage.EncryptedJsonFile
import com.qx.dmsounds.storage.InspectorEntry
import com.qx.dmsounds.storage.MessageArchive
import com.qx.dmsounds.storage.Settings
import com.qx.dmsounds.storage.SoundDatabase
import com.qx.dmsounds.storage.StoredMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/** An in-memory copy of an encrypted file; every change is written back (coalesced) on a background thread. */
private class PersistedState<T>(private val file: EncryptedJsonFile<T>, scope: CoroutineScope) {
    private val _state = MutableStateFlow(file.load())
    val state: StateFlow<T> = _state.asStateFlow()
    private val pendingWrites = Channel<T>(Channel.CONFLATED)

    init {
        scope.launch(Dispatchers.IO) { for (value in pendingWrites) file.save(value) }
    }

    fun update(transform: (T) -> T) {
        pendingWrites.trySend(_state.updateAndGet(transform))
    }
}

/** Single source of truth for rules, detected conversations, saved messages, inspector log and settings. */
class ConversationRepository(
    db: SoundDatabase,
    scope: CoroutineScope,
    private val media: com.qx.dmsounds.storage.MediaVault? = null,
) {
    private val app = PersistedState(db.appData, scope)
    private val archive = PersistedState(db.messages, scope)

    val state: StateFlow<AppData> = app.state
    val messages: StateFlow<MessageArchive> = archive.state

    private fun update(transform: (AppData) -> AppData) = app.update(transform)

    // --- Rules ---

    fun upsert(conversation: Conversation) = update { d ->
        val cleaned = conversation.copy(
            displayName = conversation.displayName.trim().ifEmpty { "Unnamed" },
            matchKeys = conversation.matchKeys.map(MatchKeys::normalize).distinct(),
        )
        val exists = d.conversations.any { it.id == cleaned.id }
        d.copy(
            conversations = if (exists) d.conversations.map { if (it.id == cleaned.id) cleaned else it }
            else d.conversations + cleaned,
        )
    }

    fun delete(id: String) {
        update { d -> d.copy(conversations = d.conversations.filterNot { it.id == id }) }
        deleteMessages(id)
    }

    // --- Detected conversations ---

    fun recordDetected(parsed: ParsedNotification, now: Long = System.currentTimeMillis()) {
        val keys = parsed.identifierKeys
        if (keys.isEmpty()) return
        update { d ->
            val existing = d.detected.firstOrNull { det -> det.identifiers.any { it in keys } }
            val merged = if (existing == null) {
                DetectedConversation(
                    label = parsed.label ?: MatchKeys.valueOf(keys.first()),
                    identifiers = keys,
                    isGroup = parsed.isGroup,
                    firstSeen = now,
                    lastSeen = now,
                    count = 1,
                )
            } else {
                existing.copy(
                    label = parsed.label ?: existing.label,
                    identifiers = (keys + existing.identifiers).distinct(),
                    isGroup = existing.isGroup || parsed.isGroup,
                    lastSeen = now,
                    count = existing.count + 1,
                )
            }
            d.copy(
                detected = (listOf(merged) + d.detected.filterNot { it === existing })
                    .sortedByDescending { it.lastSeen }
                    .take(MAX_DETECTED),
            )
        }
    }

    fun forgetDetected(detected: DetectedConversation) = update { d ->
        d.copy(detected = d.detected.filterNot { it.identifiers == detected.identifiers })
    }

    // --- Saved messages ---

    /**
     * Adds messages from a notification that aren't saved yet. A notification repeats earlier messages
     * of the thread, and the chat reader may already have saved the same message from the screen
     * (with an approximate time), so the same side + text within 15 minutes counts as a duplicate.
     */
    fun saveMessages(conversationId: String, incoming: List<StoredMessage>) {
        if (incoming.isEmpty()) return
        archive.update { a ->
            val current = a.byConversation[conversationId].orEmpty()
            val recent = current.takeLast(300)
            val fresh = incoming.filter { m ->
                recent.none { it.fromMe == m.fromMe && it.text == m.text && kotlin.math.abs(it.timestamp - m.timestamp) < DUPLICATE_WINDOW_MS }
            }
            if (fresh.isEmpty()) return@update a
            val merged = (current + fresh).sortedBy { it.timestamp }.takeLast(MAX_MESSAGES_PER_CONVERSATION)
            a.copy(byConversation = a.byConversation + (conversationId to merged))
        }
    }

    /**
     * Merges the messages visible in an open chat (top to bottom). Messages already saved are
     * recognised by side + text and used as anchors, so ones newly scrolled into view get a time
     * that keeps them in the right order. Screen messages have no exact time: new ones at the
     * bottom get "now", older ones are slotted just before the next known message.
     */
    fun mergeScreenMessages(
        conversationId: String,
        visible: List<com.qx.dmsounds.conversations.ScreenMessage>,
        otherName: String?,
        now: Long = System.currentTimeMillis(),
    ) {
        if (visible.isEmpty()) return
        archive.update { a ->
            val current = a.byConversation[conversationId].orEmpty()
            val window = current.takeLast(500)
            // Index of each visible message in the archive (matching from the end), or -1.
            val used = HashSet<Int>()
            val known = visible.map { v ->
                var found = -1
                for (i in window.indices.reversed()) {
                    val m = window[i]
                    if (i !in used && m.fromMe == v.fromMe && m.text == v.text && m.kind == v.kind &&
                        (m.media == null || v.media == null || m.media == v.media)
                    ) { found = i; break }
                }
                if (found >= 0) used += found
                found
            }
            val added = ArrayList<StoredMessage>()
            visible.forEachIndexed { i, v ->
                if (known[i] >= 0) return@forEachIndexed
                val nextIdx = (i + 1 until visible.size).firstOrNull { known[it] >= 0 }
                val prevIdx = (i - 1 downTo 0).firstOrNull { known[it] >= 0 }
                val ts = when {
                    nextIdx != null -> window[known[nextIdx]].timestamp - (nextIdx - i)
                    prevIdx != null -> maxOf(now, window[known[prevIdx]].timestamp + 1) + (i - prevIdx)
                    else -> now - (visible.size - i)
                }
                added += StoredMessage(
                    timestamp = ts, sender = if (v.fromMe) "You" else otherName, text = v.text, fromMe = v.fromMe,
                    kind = v.kind, media = v.media,
                )
            }
            // A media message saved before its picture could be captured gets the picture now.
            val offset = current.size - window.size
            val upgraded = current.toMutableList()
            var changed = false
            visible.forEachIndexed { i, v ->
                val k = known[i]
                if (k >= 0 && v.media != null && window[k].media == null) {
                    upgraded[offset + k] = window[k].copy(media = v.media)
                    changed = true
                }
            }
            if (added.isEmpty() && !changed) return@update a
            val merged = (upgraded + added).sortedBy { it.timestamp }.takeLast(MAX_MESSAGES_PER_CONVERSATION)
            a.copy(byConversation = a.byConversation + (conversationId to merged))
        }
    }

    fun deleteMessages(conversationId: String) {
        media?.deleteConversation(conversationId)
        deleteArchive(conversationId)
    }

    private fun deleteArchive(conversationId: String) = archive.update { a ->
        if (conversationId !in a.byConversation) a else a.copy(byConversation = a.byConversation - conversationId)
    }

    // --- Inspector ---

    fun addInspectorEntry(entry: InspectorEntry) = update { d ->
        d.copy(inspector = (listOf(entry) + d.inspector).take(MAX_INSPECTOR))
    }

    fun clearInspector() = update { it.copy(inspector = emptyList()) }

    // --- Settings ---

    fun updateSettings(transform: (Settings) -> Settings) = update { it.copy(settings = transform(it.settings)) }

    private companion object {
        const val MAX_DETECTED = 100
        const val MAX_INSPECTOR = 40
        const val MAX_MESSAGES_PER_CONVERSATION = 10_000
        const val DUPLICATE_WINDOW_MS = 15 * 60_000L
    }
}
