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
class ConversationRepository(db: SoundDatabase, scope: CoroutineScope) {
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

    /** Adds messages not already saved (a notification repeats earlier messages of the thread). */
    fun saveMessages(conversationId: String, incoming: List<StoredMessage>) {
        if (incoming.isEmpty()) return
        archive.update { a ->
            val current = a.byConversation[conversationId].orEmpty()
            val seen = current.takeLast(200).mapTo(HashSet()) { Triple(it.timestamp, it.sender, it.text) }
            val fresh = incoming.filter { Triple(it.timestamp, it.sender, it.text) !in seen }
            if (fresh.isEmpty()) return@update a
            val merged = (current + fresh).sortedBy { it.timestamp }.takeLast(MAX_MESSAGES_PER_CONVERSATION)
            a.copy(byConversation = a.byConversation + (conversationId to merged))
        }
    }

    fun deleteMessages(conversationId: String) = archive.update { a ->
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
    }
}
