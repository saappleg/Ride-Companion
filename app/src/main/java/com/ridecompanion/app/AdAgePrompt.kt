package com.ridecompanion.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

internal class AdAgePrompt(
    private val host: Activity,
    private val root: FrameLayout,
    private val handler: Handler,
    private val campaign: AdAccess,
    private val pause: () -> Boolean,
    private val advance: () -> Unit,
) {
    private val check = AdAgeCheck(campaign)
    private var dialog: AlertDialog? = null
    private var qrBitmap: Bitmap? = null
    private var closed = false
    private val timeout = Runnable { finishPrompt() }
    private fun dp(value: Int) = (value * host.resources.displayMetrics.density).toInt()
    private fun label(text: String) = PassengerStrings.translate(host, text)
    private val button = Button(host).apply {
        text = label("Learn more")
        isAllCaps = false
        setTextColor(Color.WHITE)
        setPadding(dp(22), dp(6), dp(22), dp(6))
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(0xEB17242B.toInt())
            setStroke(dp(1), 0x80FFFFFF.toInt())
            cornerRadius = dp(28).toFloat()
        }
        minimumHeight = dp(48)
        setOnClickListener { ask() }
    }

    fun attach() {
        root.addView(button, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END).apply {
            setMargins(dp(20), 0, dp(24), dp(20))
        })
    }

    internal fun qrBitmapForTesting(): Bitmap? = qrBitmap

    private fun ask() {
        if (closed || !check.request()) return
        if (!pause()) { finishPrompt(); return }
        root.removeView(button)
        val prompt = AlertDialog.Builder(host)
            .setTitle(label("Are you 18 or older?"))
            .setMessage(campaign.brand + " " + label("is for people aged 18 and up. Confirm your age to see the QR code."))
            .setNegativeButton(label("Cancel")) { _, _ -> finishPrompt() }
            .setPositiveButton(label("Yes, I’m 18 or older")) { _, _ -> reveal() }
            .create()
        show(prompt)
        val yes = prompt.getButton(AlertDialog.BUTTON_POSITIVE)
        yes.isAllCaps = false
        yes.isEnabled = false
        yes.postDelayed({ if (dialog === prompt && !closed) yes.isEnabled = true }, 500L)
        prompt.getButton(AlertDialog.BUTTON_NEGATIVE).apply {
            isAllCaps = false
            requestFocus()
        }
    }

    private fun reveal() {
        if (closed || host.isFinishing || host.isDestroyed) return
        val url = check.confirm() ?: return
        dialog?.dismiss()
        val metrics = host.resources.displayMetrics
        val side = minOf(dp(226), (metrics.heightPixels * 0.44).toInt(), (metrics.widthPixels * 0.65).toInt())
        if (side < 120) { finishPrompt(); return }
        val bitmap = runCatching {
            val bits = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, side, side)
            val pixels = IntArray(side * side) { i ->
                if (bits[i % side, i / side]) Color.BLACK else Color.WHITE
            }
            Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888)
        }.getOrNull() ?: run { finishPrompt(); return }
        qrBitmap = bitmap
        val qr = ImageView(host).apply {
            setImageBitmap(bitmap)
            contentDescription = campaign.brand + " QR code"
            scaleType = ImageView.ScaleType.CENTER
        }
        val box = FrameLayout(host).apply {
            addView(qr, FrameLayout.LayoutParams(side, side, Gravity.CENTER))
        }
        show(AlertDialog.Builder(host)
            .setTitle(campaign.brand)
            .setView(box)
            .setPositiveButton(label("Done")) { _, _ -> finishPrompt() }
            .create())
    }

    private fun show(next: AlertDialog) {
        dialog = next
        next.setOnCancelListener { finishPrompt() }
        next.setOnShowListener {
            next.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        next.show()
        next.getButton(AlertDialog.BUTTON_POSITIVE)?.isAllCaps = false
        next.getButton(AlertDialog.BUTTON_NEGATIVE)?.isAllCaps = false
        next.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, 15_000L)
    }

    private fun finishPrompt() {
        if (closed) return
        close()
        advance()
    }

    fun close() {
        if (closed) return
        closed = true
        check.close()
        handler.removeCallbacks(timeout)
        root.removeView(button)
        dialog?.dismiss()
        dialog = null
        qrBitmap?.recycle()
        qrBitmap = null
    }
}
