package com.ridecompanion.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores small secret values encrypted with an Android Keystore AES/GCM key.
 * Legacy plaintext values are migrated on first read. New values are never written
 * in plaintext, and secret values are never logged.
 */
internal object SecureSecretStore {
    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "ride_companion_secure_secrets_v1"
    private const val ENCRYPTED_PREFIX = "secure_secret_v1_"
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    fun put(context: Context, name: String, value: String): Boolean {
        if (name.isBlank()) return false
        if (value.isBlank()) return remove(context, name)
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val encrypted = runCatching { encrypt(value) }.getOrNull() ?: return false
        return runCatching {
            prefs.edit()
                .putString(encryptedKey(name), encrypted)
                .remove(name)
                .commit()
        }.getOrDefault(false)
    }

    fun get(context: Context, name: String): String? {
        if (name.isBlank()) return null
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val encrypted = prefs.getString(encryptedKey(name), null)
        if (encrypted != null) {
            return runCatching { decrypt(encrypted) }.getOrNull()
        }
        val legacy = prefs.getString(name, null) ?: return null
        if (legacy.isBlank()) {
            runCatching { prefs.edit().remove(name).commit() }
            return null
        }
        // If secure storage is unavailable, keep the old value readable. Never write plaintext again.
        if (put(context, name, legacy)) return legacy
        return legacy
    }

    fun remove(context: Context, name: String): Boolean {
        if (name.isBlank()) return false
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        return runCatching {
            prefs.edit()
                .remove(encryptedKey(name))
                .remove(name)
                .commit()
        }.getOrDefault(false)
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String? {
        val encrypted = Base64.decode(stored, Base64.NO_WRAP)
        if (encrypted.size <= GCM_IV_LENGTH_BYTES) return null
        val iv = encrypted.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val cipherText = encrypted.copyOfRange(GCM_IV_LENGTH_BYTES, encrypted.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return String(cipher.doFinal(cipherText), StandardCharsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build(),
            )
            generateKey()
        }
    }

    private fun encryptedKey(name: String): String = ENCRYPTED_PREFIX + name
}
