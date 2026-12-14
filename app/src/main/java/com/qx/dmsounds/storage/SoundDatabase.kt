package com.qx.dmsounds.storage

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import com.qx.dmsounds.conversations.Conversation
import com.qx.dmsounds.conversations.DetectedConversation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException

@Serializable
data class Settings(
    /** Set once the first-launch setup flow has been completed or skipped. */
    val onboardingDone: Boolean = false,
    /** Only react to notifications that look like DMs (not likes, comments, follows…). */
    val onlyDms: Boolean = true,
    /** Stay quiet when the phone is on silent/vibrate or Do Not Disturb would block Instagram. */
    val respectSilentMode: Boolean = true,
    /** Also post our own (silent) notification naming the conversation and sound. */
    val showCompanionNotification: Boolean = false,
    /** Keep a redacted log of Instagram notification metadata on this phone. */
    val inspectorEnabled: Boolean = true,
)

@Serializable
data class InspectorField(val name: String, val value: String)

/** One Instagram notification as seen by the listener, with message text redacted. */
@Serializable
data class InspectorEntry(
    val time: Long,
    val packageName: String,
    val summary: String,
    val fields: List<InspectorField>,
)

@Serializable
data class AppData(
    val conversations: List<Conversation> = emptyList(),
    val detected: List<DetectedConversation> = emptyList(),
    val inspector: List<InspectorEntry> = emptyList(),
    val settings: Settings = Settings(),
)

/**
 * A saved DM. [fromMe] is true for your own messages. For media, [kind] says what it is, [text] is a
 * label such as "📷 Photo", and [media] names an encrypted image in [MediaVault] (if one was captured).
 */
@Serializable
data class StoredMessage(
    val timestamp: Long,
    val sender: String?,
    val text: String,
    val fromMe: Boolean = false,
    val kind: MessageKind = MessageKind.TEXT,
    val media: String? = null,
)

@Serializable
enum class MessageKind(val emoji: String, val label: String) {
    TEXT("", "Message"),
    PHOTO("📷", "Photo"),
    VIDEO("🎬", "Video"),
    VOICE("🎤", "Voice message"),
    REEL("🎞️", "Shared reel"),
    POST("🖼️", "Shared post"),
    STICKER("✨", "Sticker"),
    LINK("🔗", "Link"),
    MEDIA("📎", "Attachment"),
}

/** Saved messages, keyed by [Conversation.id]. */
@Serializable
data class MessageArchive(val byConversation: Map<String, List<StoredMessage>> = emptyMap())

/**
 * A JSON document stored encrypted with [CryptoBox]. Writes are atomic (temp file + rename), so a
 * crash mid-write never leaves a half-written file.
 */
class EncryptedJsonFile<T>(
    dir: File,
    name: String,
    private val serializer: KSerializer<T>,
    private val empty: () -> T,
) {
    private val file = AtomicFile(File(dir, name))
    private val label = name

    fun load(): T = try {
        json.decodeFromString(serializer, CryptoBox.decrypt(file.readFully()).decodeToString())
    } catch (_: FileNotFoundException) {
        empty()
    } catch (e: Exception) {
        // Wrong key (e.g. data restored onto another phone) or a corrupted file: it can't be read by anyone.
        Log.e(TAG, "Could not decrypt $label, starting fresh", e)
        empty()
    }

    fun save(value: T) {
        val bytes = CryptoBox.encrypt(json.encodeToString(serializer, value).encodeToByteArray())
        val out = file.startWrite()
        try {
            out.write(bytes)
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            Log.e(TAG, "Could not save $label", e)
        }
    }

    fun exists(): Boolean = file.baseFile.exists()

    private companion object {
        const val TAG = "EncryptedJsonFile"
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    }
}

/** All app files, in app-private storage, encrypted. Nothing is ever stored in plain text. */
class SoundDatabase(context: Context) {
    private val dir = context.filesDir
    val appData = EncryptedJsonFile(dir, "app_data.enc", AppData.serializer()) { AppData() }
    val messages = EncryptedJsonFile(dir, "messages.enc", MessageArchive.serializer()) { MessageArchive() }

    init {
        // Pre-encryption development builds wrote plain JSON. Migrate it once, then delete it.
        val legacy = File(dir, "dm_sounds.json")
        if (legacy.exists()) {
            if (!appData.exists()) {
                runCatching {
                    appData.save(
                        Json { ignoreUnknownKeys = true }.decodeFromString(AppData.serializer(), legacy.readText()),
                    )
                }
            }
            legacy.delete()
        }
    }
}
