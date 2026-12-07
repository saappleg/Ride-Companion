package com.ridecompanion.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.util.Locale

/** Shared MIME fallback for document providers that omit or generalize media types. */
object AdMediaTypes {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "avif", "heic")
    private val videoExtensions = setOf("mp4", "m4v", "3gp", "3gpp", "webm", "mkv", "mov")

    fun mimeType(context: Context, uri: Uri): String? {
        val declared = runCatching { context.contentResolver.getType(uri) }.getOrNull()
            ?.takeUnless { it.equals("application/octet-stream", ignoreCase = true) }
        if (declared?.startsWith("image/", ignoreCase = true) == true ||
            declared?.startsWith("video/", ignoreCase = true) == true) return declared.lowercase(Locale.ROOT)
        val displayName = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        val candidate = displayName ?: uri.lastPathSegment.orEmpty()
        val extension = candidate.substringAfterLast('.', "").substringBefore('?').lowercase(Locale.ROOT)
        return when (extension) {
            in imageExtensions -> when (extension) {
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                "bmp" -> "image/bmp"
                "avif" -> "image/avif"
                else -> "image/heic"
            }
            in videoExtensions -> when (extension) {
                "webm" -> "video/webm"
                "3gp", "3gpp" -> "video/3gpp"
                else -> "video/mp4"
            }
            else -> declared?.lowercase(Locale.ROOT)
        }
    }

    fun isSupported(context: Context, uri: Uri): Boolean =
        mimeType(context, uri)?.let { it.startsWith("image/") || it.startsWith("video/") } == true

    fun isVideo(context: Context, uri: Uri): Boolean = mimeType(context, uri)?.startsWith("video/") == true
}
