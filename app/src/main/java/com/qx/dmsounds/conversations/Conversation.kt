package com.qx.dmsounds.conversations

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * A rule: "when a DM from this conversation arrives, play this sound".
 *
 * [matchKeys] are identifiers in the form `kind:value` (see [IdKind]), e.g.
 * `shortcut:340282366841710300949128123456789`, `name:alex`.
 * A rule matches when any of its keys equals any identifier parsed from the notification.
 */
@Serializable
data class Conversation(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val matchKeys: List<String> = emptyList(),
    val soundUri: String? = null,
    val soundName: String? = null,
    val enabled: Boolean = true,
    /** Save this conversation's incoming messages (encrypted) as their notifications arrive. */
    val saveMessages: Boolean = false,
    val isGroup: Boolean = false,
)

/** A conversation seen in an Instagram notification, offered to the user for a sound. */
@Serializable
data class DetectedConversation(
    val label: String,
    val identifiers: List<String>,
    val isGroup: Boolean,
    val firstSeen: Long,
    val lastSeen: Long,
    val count: Int,
)

/**
 * Kinds of identifier we can pull from a notification, most stable first.
 * Which of these Instagram actually fills in is exactly what the Inspector screen is for.
 */
enum class IdKind(val prefix: String, val stable: Boolean, val label: String) {
    SHORTCUT("shortcut", true, "Conversation shortcut ID"),
    LOCUS("locus", true, "Locus ID"),
    TAG("tag", true, "Notification tag"),
    PERSON("person", true, "Sender person key"),
    NAME("name", false, "Name");

    companion object {
        fun fromPrefix(prefix: String): IdKind? = entries.firstOrNull { it.prefix == prefix }
    }
}

data class Identifier(val kind: IdKind, val value: String) {
    val key: String get() = MatchKeys.normalize("${kind.prefix}:$value")
}

object MatchKeys {
    /** Canonical form: known prefix, trimmed value; names are case-insensitive. Bare text means a name. */
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        val prefix = trimmed.substringBefore(':', "")
        val kind = IdKind.fromPrefix(prefix.lowercase())
        return if (kind == null) {
            "name:" + trimmed.lowercase()
        } else {
            val value = trimmed.substringAfter(':').trim()
            kind.prefix + ":" + if (kind == IdKind.NAME) value.lowercase() else value
        }
    }

    fun kindOf(key: String): IdKind? = IdKind.fromPrefix(normalize(key).substringBefore(':'))

    fun valueOf(key: String): String = normalize(key).substringAfter(':')

    fun isStable(key: String): Boolean = kindOf(key)?.stable == true
}
