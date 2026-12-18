package com.ridecompanion.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer

/**
 * Recognizes this project's old and current ad exports. It reads only driver-selected local media.
 * The result is used to remove obsolete ads and gate the two current branded designs.
 */
internal object AdMediaAudit {
    private const val MAX_VISUAL_EDGE = 1280

    fun identify(context: Context, uri: Uri): AdAccess {
        if (uri.scheme != "content") return AdAccess.ORDINARY

        val descriptor = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r") }.getOrNull()
        val exact = descriptor?.use { asset ->
            runCatching { AdAccess.identify(asset.length) { asset.createInputStream() } }.getOrNull()
        } ?: AdAccess.ORDINARY
        if (exact != AdAccess.ORDINARY) return exact

        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        val mime = AdMediaTypes.mimeType(context, uri).orEmpty()

        if (mime.startsWith("image/")) {
            val visual = identifyImage(context, uri)
            if (visual != AdAccess.ORDINARY) return visual
        } else if (mime.startsWith("video/")) {
            val visual = identifyVideo(context, uri)
            if (visual != AdAccess.ORDINARY) return visual
        }
        return AdAccess.identifyName(name)
    }

    private fun identifyImage(context: Context, uri: Uri): AdAccess {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return AdAccess.ORDINARY

        var sampleSize = 1
        while (maxOf(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > MAX_VISUAL_EDGE) {
            sampleSize *= 2
        }
        val bitmap = runCatching {
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        }.getOrNull() ?: return AdAccess.ORDINARY

        return try {
            identifyBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun identifyVideo(context: Context, uri: Uri): AdAccess {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                ?: return AdAccess.ORDINARY
            if (durationMs < 10_000L || durationMs > 45_000L) return AdAccess.ORDINARY

            val qrTimes = listOf(10_250L, 11_500L, durationMs * 5 / 6, durationMs - 600L)
                .distinct()
                .filter { it >= 10_000L && it < durationMs }
            for (timeMs in qrTimes) {
                val frame = retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: continue
                val access = try {
                    identifyQr(frame)
                } finally {
                    frame.recycle()
                }
                if (access != AdAccess.ORDINARY) return access
            }

            val firstFrame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: return AdAccess.ORDINARY
            try {
                identifyBitmap(firstFrame)
            } finally {
                firstFrame.recycle()
            }
        } catch (_: Exception) {
            AdAccess.ORDINARY
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun identifyBitmap(bitmap: Bitmap): AdAccess {
        identifyQr(bitmap).takeIf { it != AdAccess.ORDINARY }?.let { return it }
        val tiny = Bitmap.createScaledBitmap(bitmap, 8, 8, true)
        val pixels = IntArray(64)
        tiny.getPixels(pixels, 0, 8, 0, 0, 8, 8)
        if (tiny !== bitmap) tiny.recycle()
        val luminance = pixels.map { pixel ->
            (0.299 * ((pixel shr 16) and 0xff) +
                0.587 * ((pixel shr 8) and 0xff) +
                0.114 * (pixel and 0xff)).toInt()
        }
        val average = luminance.average()
        var hash = 0L
        luminance.forEachIndexed { index, value ->
            if (value >= average) hash = hash or (1L shl index)
        }
        return AdAccess.identifyVisualHash(hash)
    }

    private fun identifyQr(bitmap: Bitmap): AdAccess {
        val scale = minOf(1f, MAX_VISUAL_EDGE.toFloat() / maxOf(bitmap.width, bitmap.height))
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true,
        ) else bitmap
        try {
            val pixels = IntArray(scaled.width * scaled.height)
            scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
            val source = RGBLuminanceSource(scaled.width, scaled.height, pixels)
            val reader = MultiFormatReader().apply {
                setHints(mapOf(DecodeHintType.TRY_HARDER to true))
            }
            val result = runCatching { reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))) }.getOrNull()
            reader.reset()
            return result?.text?.let(AdAccess::identifyQr) ?: AdAccess.ORDINARY
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }
    }
}
