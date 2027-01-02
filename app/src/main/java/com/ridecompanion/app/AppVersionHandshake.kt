package com.ridecompanion.app

import android.content.Context

internal enum class AppVersionRelation {
    MATCH,
    PHONE_NEWER,
    TABLET_NEWER,
    VERSION_NAME_DIFFERS,
    UNKNOWN,
}

/** Compares the app builds running on the phone and tablet. */
internal object AppVersionHandshake {
    const val KEY_APP_VERSION_NAME = "appVersionName"
    const val KEY_APP_VERSION_CODE = "appVersionCode"
    const val PREF_PEER_VERSION_NAME = "peer_app_version_name"
    const val PREF_PEER_VERSION_CODE = "peer_app_version_code"

    data class PeerVersion(val name: String, val code: Int)

    fun relation(
        localIsPhone: Boolean,
        localName: String,
        localCode: Int,
        remoteName: String,
        remoteCode: Int,
    ): AppVersionRelation {
        if (remoteCode <= 0 || remoteName.isBlank()) return AppVersionRelation.UNKNOWN
        if (localCode != remoteCode) {
            val phoneIsNewer = if (localIsPhone) localCode > remoteCode else localCode < remoteCode
            return if (phoneIsNewer) AppVersionRelation.PHONE_NEWER else AppVersionRelation.TABLET_NEWER
        }
        if (localName.trim() != remoteName.trim()) return AppVersionRelation.VERSION_NAME_DIFFERS
        return AppVersionRelation.MATCH
    }

    fun mismatchMessage(
        localIsPhone: Boolean,
        localName: String,
        localCode: Int,
        remoteName: String,
        remoteCode: Int,
    ): String {
        val local = format(localName, localCode)
        val remote = format(remoteName, remoteCode)
        return when (relation(localIsPhone, localName, localCode, remoteName, remoteCode)) {
            AppVersionRelation.MATCH -> "Phone and tablet app versions match."
            AppVersionRelation.PHONE_NEWER -> {
                if (localIsPhone) "Update the tablet to $local. It is running $remote."
                else "Update the tablet to $remote. It is running $local."
            }
            AppVersionRelation.TABLET_NEWER -> {
                if (localIsPhone) "Update the phone to $remote. It is running $local."
                else "Update the phone to $local. It is running $remote."
            }
            AppVersionRelation.VERSION_NAME_DIFFERS ->
                "Phone and tablet app versions differ ($local and $remote). Update both devices to the same version."
            AppVersionRelation.UNKNOWN -> {
                if (localIsPhone) "Connect the tablet to compare app versions."
                else "Connect the phone to compare app versions."
            }
        }
    }

    fun readPeerVersion(context: Context): PeerVersion? {
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        val name = prefs.getString(PREF_PEER_VERSION_NAME, "").orEmpty().trim()
        val code = prefs.getInt(PREF_PEER_VERSION_CODE, 0)
        if (name.isBlank() || code <= 0) return null
        return PeerVersion(name, code)
    }

    fun storePeerVersion(context: Context, name: String, code: Int) {
        val cleanName = name.trim().take(40)
        if (cleanName.isBlank() || code <= 0) return
        val prefs = context.getSharedPreferences(BridgeProtocol.PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(PREF_PEER_VERSION_NAME, "") == cleanName &&
            prefs.getInt(PREF_PEER_VERSION_CODE, 0) == code
        ) return
        prefs.edit()
            .putString(PREF_PEER_VERSION_NAME, cleanName)
            .putInt(PREF_PEER_VERSION_CODE, code)
            .apply()
    }

    private fun format(name: String, code: Int): String {
        val cleanName = name.trim()
        return if (cleanCode(code) && cleanName.isNotBlank()) "$cleanName (build $code)" else cleanName
    }

    private fun cleanCode(code: Int): Boolean = code > 0
}
