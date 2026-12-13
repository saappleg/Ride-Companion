package com.ridecompanion.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal data class SavedWifiCredentials(val ssid: String, val password: String)

internal enum class WifiQrError {
    EMPTY_SSID,
    SSID_TOO_LONG,
    SSID_CONTROL_CHARACTER,
    PASSWORD_LENGTH,
    PASSWORD_CONTROL_CHARACTER,
    STORAGE_FAILURE,
}

internal data class WifiQrValidation(val payload: String? = null, val error: WifiQrError? = null) {
    val isValid: Boolean get() = payload != null && error == null
}

internal sealed interface WifiCredentialLoad {
    data object NotConfigured : WifiCredentialLoad
    data class Configured(val credentials: SavedWifiCredentials) : WifiCredentialLoad
    data object Unavailable : WifiCredentialLoad
}

/** Builds Wi-Fi QR payloads locally and stores credentials encrypted with Android Keystore. */
internal object WifiQrCode {
    private const val KEY_ALIAS = "ride_companion_guest_wifi_v1"
    private const val ENCRYPTED_CREDENTIALS_KEY = "rider_wifi_credentials_encrypted"
    private const val GCM_IV_LENGTH_BYTES = 12
    private const val GCM_TAG_LENGTH_BITS = 128

    fun validate(ssid: String, password: String): WifiQrValidation {
        if (ssid.isBlank()) return WifiQrValidation(error = WifiQrError.EMPTY_SSID)
        if (ssid.toByteArray(StandardCharsets.UTF_8).size > 32) {
            return WifiQrValidation(error = WifiQrError.SSID_TOO_LONG)
        }
        if (ssid.any { Character.isISOControl(it.code) }) {
            return WifiQrValidation(error = WifiQrError.SSID_CONTROL_CHARACTER)
        }
        if (password.any { Character.isISOControl(it.code) }) {
            return WifiQrValidation(error = WifiQrError.PASSWORD_CONTROL_CHARACTER)
        }

        val passwordBytes = password.toByteArray(StandardCharsets.UTF_8).size
        val isHexadecimalKey = password.length == 64 && password.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }
        if (password.isNotEmpty() && !isHexadecimalKey && passwordBytes !in 8..63) {
            return WifiQrValidation(error = WifiQrError.PASSWORD_LENGTH)
        }

        val encodedSsid = escape(ssid)
        val payload = if (password.isEmpty()) {
            "WIFI:T:nopass;S:$encodedSsid;H:false;;"
        } else {
            "WIFI:T:WPA;S:$encodedSsid;P:${escape(password)};H:false;;"
        }
        return WifiQrValidation(payload = payload)
    }

    fun createBitmap(payload: String, size: Int = 480): android.graphics.Bitmap {
        require(size in 128..1024) { "QR code size must be between 128 and 1024 pixels." }
        val matrix = MultiFormatWriter().encode(
            payload,
            BarcodeFormat.QR_CODE,
            size,
            size,
            mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to 2,
            ),
        )
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
        }
        return android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, size, 0, 0, size, size)
        }
    }

    fun save(context: Context, ssid: String, password: String): WifiQrValidation {
        val validation = validate(ssid, password)
        if (!validation.isValid) return validation

        val clearText = JSONObject()
            .put("ssid", ssid)
            .put("password", password)
            .toString()
            .toByteArray(StandardCharsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val encrypted = cipher.doFinal(clearText)
        val stored = cipher.iv + encrypted
        val persisted = runCatching {
            context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(ENCRYPTED_CREDENTIALS_KEY, Base64.encodeToString(stored, Base64.NO_WRAP))
                .commit()
        }.getOrDefault(false)
        return if (persisted) validation else WifiQrValidation(error = WifiQrError.STORAGE_FAILURE)
    }

    fun load(context: Context): WifiCredentialLoad {
        val stored = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
            .getString(ENCRYPTED_CREDENTIALS_KEY, null)
            ?: return WifiCredentialLoad.NotConfigured
        return runCatching {
            val encrypted = Base64.decode(stored, Base64.NO_WRAP)
            require(encrypted.size > GCM_IV_LENGTH_BYTES)
            val iv = encrypted.copyOfRange(0, GCM_IV_LENGTH_BYTES)
            val cipherText = encrypted.copyOfRange(GCM_IV_LENGTH_BYTES, encrypted.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val clearText = cipher.doFinal(cipherText).toString(StandardCharsets.UTF_8)
            val json = JSONObject(clearText)
            val ssid = json.optString("ssid")
            val password = json.optString("password")
            if (!validate(ssid, password).isValid) null else SavedWifiCredentials(ssid, password)
        }.fold(
            onSuccess = { credentials ->
                credentials?.let(WifiCredentialLoad::Configured) ?: WifiCredentialLoad.Unavailable
            },
            onFailure = { WifiCredentialLoad.Unavailable },
        )
    }

    fun clear(context: Context): Boolean {
        val preferencesCleared = runCatching {
            context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(ENCRYPTED_CREDENTIALS_KEY)
                .commit()
        }.getOrDefault(false)
        val keyCleared = runCatching {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS)
            true
        }.getOrDefault(false)
        return preferencesCleared && keyCleared
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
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

    private fun escape(value: String): String = buildString(value.length) {
        value.forEach { character ->
            if (character == '\\' || character == ';' || character == ',' || character == '"') append('\\')
            append(character)
        }
    }
}
