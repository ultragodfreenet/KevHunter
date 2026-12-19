package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts imported VPN configuration files (which may hold private keys or certs)
 * using an Android Keystore hardware-backed AES-256-GCM key.
 */
class SecureConfigStore(private val context: Context) {

    private val dir: File by lazy {
        File(context.noBackupFilesDir, "taragon_configs").apply { mkdirs() }
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            .apply { init(spec) }
            .generateKey()
    }

    fun saveEncrypted(fileKey: String, plaintext: String) {
        val safeKey = fileKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + ciphertext.size)
        combined[0] = iv.size.toByte()
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(ciphertext, 0, combined, 1 + iv.size, ciphertext.size)
        val encoded = Base64.encodeToString(combined, Base64.NO_WRAP)
        File(dir, "$safeKey.enc").writeText(encoded, Charsets.UTF_8)
    }

    fun readDecrypted(fileKey: String): String? {
        val safeKey = fileKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val file = File(dir, "$safeKey.enc")
        if (!file.exists()) return null
        return try {
            val combined = Base64.decode(file.readText(Charsets.UTF_8), Base64.NO_WRAP)
            val ivLen = combined[0].toInt() and 0xFF
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    fun deleteEncrypted(fileKey: String) {
        val safeKey = fileKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val file = File(dir, "$safeKey.enc")
        if (file.exists()) file.delete()
    }

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "kevhunter_taragon_config_aes"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
