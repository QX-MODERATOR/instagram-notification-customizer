package com.qx.dmsounds.storage

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts everything the app writes to disk with AES-256-GCM.
 *
 * The key is generated inside the Android Keystore (hardware-backed on most phones) and is
 * non-exportable: no other app, no backup and no file copy of the data can be decrypted — only this
 * app, on this phone. Uninstalling the app destroys the key and therefore the data.
 *
 * File format: [1 byte version][12 byte IV][ciphertext + 16 byte GCM tag]. GCM also authenticates,
 * so a tampered file fails to decrypt instead of producing garbage.
 */
object CryptoBox {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "dm_sounds_data_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val VERSION: Byte = 1
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128

    @Synchronized
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                // No user-authentication requirement: the notification listener must be able to save
                // incoming messages in the background while the phone is locked.
                .build(),
        )
        return generator.generateKey()
    }

    fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key()) // Keystore picks a fresh random IV
        val iv = cipher.iv
        require(iv.size == IV_SIZE) { "Unexpected IV size ${iv.size}" }
        val body = cipher.doFinal(plain)
        return byteArrayOf(VERSION) + iv + body
    }

    fun decrypt(data: ByteArray): ByteArray {
        require(data.size > 1 + IV_SIZE && data[0] == VERSION) { "Not an encrypted file of a known version" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, data, 1, IV_SIZE))
        return cipher.doFinal(data, 1 + IV_SIZE, data.size - 1 - IV_SIZE)
    }
}
