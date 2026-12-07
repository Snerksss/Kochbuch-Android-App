package com.snerksss.kochbuch.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SessionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("kochbuch_prefs", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL) ?: DEFAULT_SERVER_URL
        set(value) {
            val cleaned = value.trim().trimEnd('/')
            prefs.edit().putString(KEY_SERVER_URL, cleaned.ifEmpty { DEFAULT_SERVER_URL }).apply()
        }

    var accessToken: String?
        get() = readSecret(KEY_ACCESS_TOKEN)
        set(value) = writeSecret(KEY_ACCESS_TOKEN, value)

    var refreshToken: String?
        get() = readSecret(KEY_REFRESH_TOKEN)
        set(value) = writeSecret(KEY_REFRESH_TOKEN, value)

    var activeHouseholdId: String?
        get() = prefs.getString(KEY_HOUSEHOLD_ID, null)
        set(value) = prefs.edit().putString(KEY_HOUSEHOLD_ID, value).apply()

    var darkModePref: String
        get() = prefs.getString(KEY_DARK_MODE, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_DARK_MODE, value).apply()

    var recipePageSize: Int
        get() {
            val saved = prefs.getInt(KEY_RECIPE_PAGE_SIZE, DEFAULT_PAGE_SIZE)
            return if (saved in ALLOWED_PAGE_SIZES) saved else DEFAULT_PAGE_SIZE
        }
        set(value) {
            val valid = if (value in ALLOWED_PAGE_SIZES) value else DEFAULT_PAGE_SIZE
            prefs.edit().putInt(KEY_RECIPE_PAGE_SIZE, valid).apply()
        }

    fun clearAuth() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_HOUSEHOLD_ID)
            .apply()
    }

    private fun readSecret(key: String): String? {
        val raw = prefs.getString(key, null) ?: return null
        if (!raw.startsWith(ENC_PREFIX)) {
            // Transparently migrate legacy plaintext token to encrypted storage
            writeSecret(key, raw)
            return raw
        }
        return decrypt(raw.removePrefix(ENC_PREFIX))
    }

    private fun writeSecret(key: String, value: String?) {
        if (value == null) {
            prefs.edit().remove(key).apply()
            return
        }
        val encrypted = encrypt(value)
        val stored = if (encrypted != null) "$ENC_PREFIX$encrypted" else value
        prefs.edit().putString(key, stored).apply()
    }

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            gen.init(spec)
            gen.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun encrypt(plaintext: String): String? {
        return try {
            val key = getOrCreateKey() ?: return null
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + ciphertext.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val key = getOrCreateKey() ?: return null
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size <= GCM_IV_LENGTH) return null
            val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
            val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val DEFAULT_SERVER_URL = "https://api.kochbuch.lenaundsimon.de"
        const val DEFAULT_PAGE_SIZE = 24
        val ALLOWED_PAGE_SIZES = listOf(12, 24, 50, 100)
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_HOUSEHOLD_ID = "household_id"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_RECIPE_PAGE_SIZE = "recipe_page_size"

        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "kochbuch_session_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
        private const val ENC_PREFIX = "enc_v1:"
    }
}
