package com.noah060315.oneuimusic.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.noah060315.oneuimusic.data.model.AccountSession
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Persists YouTube Music session credentials encrypted with an Android Keystore AES-256-GCM key
 * inside `noBackupFilesDir`, keeping cookies and session tokens encrypted at rest and excluded
 * from cloud/device backups. Never logs session contents.
 */
class AccountSessionStore(context: Context) {

    private val appContext = context.applicationContext
    private val json = Json { ignoreUnknownKeys = true }
    private val sessionFile: File
        get() = File(appContext.noBackupFilesDir, SESSION_FILE_NAME)

    fun load(): AccountSession? {
        val file = sessionFile
        if (!file.exists()) return null
        return runCatching {
            val payload = file.readBytes()
            if (payload.size <= GCM_IV_LENGTH_BYTES) return null
            val iv = payload.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val ciphertext = payload.copyOfRange(GCM_IV_LENGTH_BYTES, payload.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val plaintext = cipher.doFinal(ciphertext)
            json.decodeFromString<AccountSession>(plaintext.toString(Charsets.UTF_8))
                .takeIf { it.hasValidAuthCookie }
        }.onFailure {
            // Wipe corrupted or key-invalidated blob so the user can sign in cleanly.
            clear()
        }.getOrNull()
    }

    fun save(session: AccountSession): Boolean = runCatching {
        val plaintext = json.encodeToString(session).toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        val output = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, output, 0, iv.size)
        System.arraycopy(ciphertext, 0, output, iv.size, ciphertext.size)

        val target = sessionFile
        val tmp = File(target.parentFile, "$SESSION_FILE_NAME.tmp")
        tmp.writeBytes(output)
        if (!tmp.renameTo(target)) {
            target.writeBytes(output)
            tmp.delete()
        }
        true
    }.getOrDefault(false)

    fun clear() {
        runCatching {
            val file = sessionFile
            if (file.exists()) file.delete()
            val tmp = File(file.parentFile, "$SESSION_FILE_NAME.tmp")
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "oneui_music_yt_session_key"
        const val SESSION_FILE_NAME = "yt_session.enc"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}
