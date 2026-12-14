package com.qx.dmsounds.notifications

import android.app.Notification
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import com.qx.dmsounds.conversations.IdKind
import com.qx.dmsounds.conversations.Identifier
import com.qx.dmsounds.conversations.ParsedNotification
import com.qx.dmsounds.storage.InspectorEntry
import com.qx.dmsounds.storage.InspectorField
import com.qx.dmsounds.storage.StoredMessage

object NotificationParser {
    val INSTAGRAM_PACKAGES = setOf("com.instagram.android", "com.instagram.lite")

    fun isInstagram(packageName: String) = packageName in INSTAGRAM_PACKAGES

    /** Extras that carry message content: never shown or stored, only their length. */
    private val REDACTED_EXTRAS = setOf(
        Notification.EXTRA_TEXT,
        Notification.EXTRA_BIG_TEXT,
        Notification.EXTRA_TEXT_LINES,
        Notification.EXTRA_MESSAGES,
        Notification.EXTRA_HISTORIC_MESSAGES,
        Notification.EXTRA_REMOTE_INPUT_HISTORY,
        "android.remoteInputHistoryItems",
        "android.selfDisplayName",
    )

    fun parse(sbn: StatusBarNotification): ParsedNotification {
        val n = sbn.notification
        val extras = n.extras ?: Bundle.EMPTY
        val style = messagingStyle(n)

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        val conversationTitle = (style?.conversationTitle ?: extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE))
            ?.toString()?.trim()
        val isGroup = style?.isGroupConversation ?: extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION)
        val lastMessage = style?.messages?.lastOrNull()
        val sender: Person? = lastMessage?.person
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()

        val ids = mutableListOf<Identifier>()
        n.shortcutId.nonBlank()?.let { ids += Identifier(IdKind.SHORTCUT, it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            n.locusId?.id.nonBlank()?.let { ids += Identifier(IdKind.LOCUS, it) }
        }
        sbn.tag.nonBlank()?.let { ids += Identifier(IdKind.TAG, it) }
        // In a group the sender changes per message, so their key doesn't identify the conversation.
        if (!isGroup) sender?.key.nonBlank()?.let { ids += Identifier(IdKind.PERSON, it) }

        val name = if (isGroup) {
            conversationTitle.nonBlank() ?: title.notAppName()
        } else {
            sender?.name?.toString().nonBlank()
                ?: conversationTitle.nonBlank()
                ?: title.notAppName()
                ?: senderPrefix(text)
        }
        name?.let { ids += Identifier(IdKind.NAME, it) }

        val looksLikeDm = style != null ||
            n.category == Notification.CATEGORY_MESSAGE ||
            listOf(n.channelId, sbn.tag, n.group).any { it?.contains("direct", ignoreCase = true) == true }

        return ParsedNotification(
            packageName = sbn.packageName,
            sbnKey = sbn.key,
            postTime = sbn.postTime,
            identifiers = ids,
            label = name ?: conversationTitle ?: title,
            isDirectMessage = looksLikeDm,
            isGroup = isGroup,
            isGroupSummary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0,
            contentFingerprint = listOf(
                text,
                lastMessage?.text?.toString(),
                lastMessage?.timestamp,
                style?.messages?.size,
            ).hashCode(),
        )
    }

    /**
     * The message content of a notification, used only for conversations where the user turned on
     * "Save messages". Instagram's messaging notifications usually carry the last few messages of the
     * thread; duplicates are dropped by the repository.
     */
    fun extractMessages(sbn: StatusBarNotification): List<StoredMessage> {
        val n = sbn.notification
        val style = messagingStyle(n)
        if (style != null && style.messages.isNotEmpty()) {
            return style.messages.mapNotNull { m ->
                val text = m.text?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val person = m.person
                StoredMessage(
                    timestamp = m.timestamp,
                    sender = person?.name?.toString() ?: style.user.name?.toString(),
                    text = text,
                    fromMe = person == null || person.key != null && person.key == style.user.key,
                )
            }
        }
        // No messaging style: fall back to the visible text.
        val extras = n.extras ?: return emptyList()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.takeIf { it.isNotBlank() } ?: return emptyList()
        val sender = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        return listOf(StoredMessage(timestamp = n.`when`.takeIf { it > 0 } ?: sbn.postTime, sender = sender, text = text))
    }

    /**
     * A readable, redacted dump of everything Android gives us about the notification.
     * This is the "what does Instagram actually expose?" test: names and IDs are kept, message text is not.
     */
    fun inspect(sbn: StatusBarNotification, parsed: ParsedNotification?): InspectorEntry {
        val n = sbn.notification
        val fields = mutableListOf<InspectorField>()
        fun add(name: String, value: Any?) {
            if (value != null && value.toString().isNotEmpty()) fields += InspectorField(name, value.toString().take(200))
        }

        if (parsed != null) {
            add("→ identifiers", parsed.identifierKeys.joinToString("\n").ifEmpty { "(none)" })
            add("→ looks like DM", parsed.isDirectMessage)
            add("→ group conversation", parsed.isGroup)
            add("→ group summary", parsed.isGroupSummary)
        }
        add("sbn.key", sbn.key)
        add("sbn.tag", sbn.tag)
        add("sbn.id", sbn.id)
        add("sbn.groupKey", sbn.groupKey)
        add("channelId", n.channelId)
        add("category", n.category)
        add("shortcutId", n.shortcutId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add("locusId", n.locusId?.id)
        add("group", n.group)
        add("sortKey", n.sortKey)
        add("flags", "0x" + Integer.toHexString(n.flags))
        add("when", n.`when`)
        add("number", n.number.takeIf { it > 0 })
        add("contentIntent", n.contentIntent?.let { "present (${it.creatorPackage})" })

        messagingStyle(n)?.let { style ->
            add("style.conversationTitle", style.conversationTitle)
            add("style.user", describe(style.user))
            style.messages.takeLast(5).forEachIndexed { i, m ->
                add("style.message[$i]", "${describe(m.person) ?: "(you)"} · ${m.text?.length ?: 0} chars hidden")
            }
        }

        val extras = n.extras ?: Bundle.EMPTY
        for (key in extras.keySet().sorted()) {
            @Suppress("DEPRECATION")
            val value = extras.get(key)
            add("extras[$key]", if (key in REDACTED_EXTRAS) redacted(value) else summarize(value))
        }

        val summary = buildString {
            append(parsed?.label ?: "(no name)")
            parsed?.identifiers?.firstOrNull { it.kind.stable }?.let { append(" · ${it.kind.prefix} ID found") }
                ?: append(" · name only")
        }
        return InspectorEntry(sbn.postTime, sbn.packageName, summary, fields)
    }

    private fun messagingStyle(n: Notification): NotificationCompat.MessagingStyle? =
        runCatching { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n) }.getOrNull()

    private fun describe(p: Person?): String? = p?.let {
        listOfNotNull(
            it.name?.let { n -> "name=$n" },
            it.key?.let { k -> "key=$k" },
            it.uri?.let { u -> "uri=$u" },
            "bot=${it.isBot}",
        ).joinToString(" ")
    }

    private fun redacted(value: Any?): String = when (value) {
        null -> "null"
        is CharSequence -> "<hidden: ${value.length} chars>"
        is Array<*> -> "<hidden: ${value.size} items>"
        is Collection<*> -> "<hidden: ${value.size} items>"
        else -> "<hidden ${value.javaClass.simpleName}>"
    }

    private fun summarize(value: Any?): String = when (value) {
        null -> "null"
        is CharSequence, is Number, is Boolean -> value.toString()
        is Bundle -> "Bundle{${value.keySet().joinToString()}}"
        is android.app.Person -> "Person(name=${value.name}, key=${value.key}, uri=${value.uri})"
        is Array<*> -> "[${value.size}] " + value.take(5).joinToString { summarize(it) }
        is Collection<*> -> "[${value.size}] " + value.take(5).joinToString { summarize(it) }
        is android.graphics.Bitmap -> "Bitmap ${value.width}x${value.height}"
        is android.graphics.drawable.Icon -> "Icon"
        is Parcelable -> value.javaClass.simpleName
        else -> value.javaClass.simpleName
    }

    private fun String?.nonBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private fun String?.notAppName(): String? = nonBlank()?.takeUnless { it.equals("instagram", ignoreCase = true) }

    /** Some notifications read "username: message". Take only the name before the colon. */
    private fun senderPrefix(text: String?): String? = text
        ?.substringBefore(':', "")
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it.length <= 40 && ' ' !in it }
}
