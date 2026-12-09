package com.arclife.app.data.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the user's own AI API key encrypted with a hardware-backed Android Keystore key
 * (AES-256-GCM). The key material never leaves the Keystore; the ciphertext lives in
 * app-private storage; nothing about it is in the APK, the repository or any backup.
 */
class AiKeyStore(context: Context, private val fileName: String = "ai_key.bin") {
    private val file = File(context.filesDir, fileName)

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    suspend fun save(apiKey: String) = withContext(Dispatchers.IO) {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val data = cipher.doFinal(apiKey.trim().toByteArray(Charsets.UTF_8))
        val out = ByteArray(1 + iv.size + data.size)
        out[0] = iv.size.toByte()
        System.arraycopy(iv, 0, out, 1, iv.size)
        System.arraycopy(data, 0, out, 1 + iv.size, data.size)
        val tmp = File(file.parentFile, "$fileName.tmp")
        tmp.writeBytes(out)
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    /** The decrypted key, or null when none is stored (or it can't be read any more). */
    suspend fun load(): String? = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext null
        try {
            val bytes = file.readBytes()
            val ivLen = bytes[0].toInt()
            val iv = bytes.copyOfRange(1, 1 + ivLen)
            val data = bytes.copyOfRange(1 + ivLen, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    fun hasKey(): Boolean = file.exists() && file.length() > 0

    suspend fun clear() = withContext(Dispatchers.IO) {
        file.delete()
        Unit
    }

    /** First and last characters only, for display ("sk-…9f2a"). */
    fun mask(key: String): String = if (key.length <= 8) "••••" else key.take(3) + "…" + key.takeLast(4)

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val ALIAS = "arclife_ai_key"
        private const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
