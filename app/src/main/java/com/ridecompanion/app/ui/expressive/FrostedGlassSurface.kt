package com.ridecompanion.app.ui.expressive

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * A restrained frosted surface for the dock and compact overlays. Android 17 QPR2+ uses the
 * platform backdrop effect; earlier versions use a high-opacity tint and outline for legibility.
 */
@Composable
fun FrostedGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    tint: Color = MaterialTheme.colorScheme.surface,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val usesPlatformBlur = supportsPlatformBackdropBlur()
    val fallbackTint = if (usesPlatformBlur) Color.Transparent else tint.copy(alpha = 0.96f)
    val outline = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(fallbackTint)
            .border(1.dp, outline, shape),
    ) {
        if (usesPlatformBlur) {
            AndroidView(
                factory = { context -> FrostedBackdropView(context).apply { update(tint) } },
                update = { it.update(tint) },
                modifier = Modifier.matchParentSize(),
            )
        }
        content()
    }
}

@SuppressLint("NewApi")
private fun supportsPlatformBackdropBlur(): Boolean {
    // SDK_INT_FULL was added after Android 14, so check the major API before reading it.
    return Build.VERSION.SDK_INT >= 36 &&
        Build.VERSION.SDK_INT_FULL >= Build.VERSION_CODES_FULL.CINNAMON_BUN_2
}

@SuppressLint("NewApi")
private class FrostedBackdropView(context: Context) : View(context) {
    private var appliedFill: Int? = null
    private var hasBackdropEffect = false

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        outlineProvider = ViewOutlineProvider.BACKGROUND
        clipToOutline = true
    }

    fun update(tint: Color) {
        val tintColor = tint.copy(alpha = 0.78f).toArgb()
        if (appliedFill != tintColor) {
            background = ColorDrawable(tintColor)
            appliedFill = tintColor
        }

        if (!hasBackdropEffect) {
            val blurRadiusPx = 24f * resources.displayMetrics.density
            setBackdropRenderEffect(
                RenderEffect.createBlurEffect(
                    blurRadiusPx,
                    blurRadiusPx,
                    Shader.TileMode.CLAMP,
                ),
            )
            hasBackdropEffect = true
        }
    }
}
