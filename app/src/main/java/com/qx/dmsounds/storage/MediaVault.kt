package com.qx.dmsounds.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Captured images (photo bubbles, video thumbnails, shared-post previews), each stored as its own
 * file encrypted with [CryptoBox]. Files are named `<conversationId>_<imageHash>.enc`, so the same
 * picture seen again is recognised and not stored twice.
 */
class MediaVault(context: Context) {
    private val dir = File(context.filesDir, "media").apply { mkdirs() }

    private fun file(name: String) = File(dir, "$name.enc")

    fun exists(name: String) = file(name).exists()

    fun save(name: String, bitmap: Bitmap): Boolean = try {
        val bytes = ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            out.toByteArray()
        }
        val tmp = File(dir, "$name.tmp")
        tmp.writeBytes(CryptoBox.encrypt(bytes))
        tmp.renameTo(file(name))
    } catch (e: Exception) {
        Log.w(TAG, "Could not save media: ${e.javaClass.simpleName}")
        false
    }

    fun load(name: String): Bitmap? = try {
        val bytes = CryptoBox.decrypt(file(name).readBytes())
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (e: Exception) {
        null
    }

    fun deleteConversation(conversationId: String) {
        dir.listFiles()?.filter { it.name.startsWith("${conversationId}_") }?.forEach { it.delete() }
    }

    private companion object {
        const val TAG = "MediaVault"
    }
}
