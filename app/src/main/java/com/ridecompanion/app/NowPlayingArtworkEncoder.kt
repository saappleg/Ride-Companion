package com.ridecompanion.app

import android.graphics.Bitmap
import android.os.Build
import android.util.Base64
import java.io.ByteArrayOutputStream

/** Bounded-resolution covers for the media card and popup, with a fixed Bluetooth payload budget. */
internal object NowPlayingArtworkEncoder {
    const val TARGET_EDGE = 320
    const val MAX_BYTES = 18_432
    private val edges = intArrayOf(TARGET_EDGE, 288, 256, 224, 192, 160, 128, 96)
    private val qualities = intArrayOf(82, 74)

    fun encode(source: Bitmap): String? {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
        for (edge in edges) {
            val scale = minOf(1f, edge.toFloat() / maxOf(source.width, source.height))
            val width = (source.width * scale).toInt().coerceAtLeast(1)
            val height = (source.height * scale).toInt().coerceAtLeast(1)
            val scaled = runCatching { Bitmap.createScaledBitmap(source, width, height, true) }.getOrNull()
                ?: continue
            // Hardware images cannot always be compressed or drawn on a software
            // canvas. Copy only this bounded thumbnail, never the full cover.
            val thumbnail = if (Build.VERSION.SDK_INT >= 26 && scaled.config == Bitmap.Config.HARDWARE) {
                runCatching { scaled.copy(Bitmap.Config.RGB_565, false) }.getOrNull()
            } else scaled
            try {
                if (thumbnail == null) continue
                val output = ByteArrayOutputStream(MAX_BYTES)
                for (quality in qualities) {
                    output.reset()
                    if (!thumbnail.compress(Bitmap.CompressFormat.JPEG, quality, output)) continue
                    if (output.size() in 1..MAX_BYTES) {
                        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                    }
                }
            } finally {
                if (thumbnail != null && thumbnail !== source) thumbnail.recycle()
                if (scaled !== source && scaled !== thumbnail) scaled.recycle()
            }
        }
        return null
    }
}
