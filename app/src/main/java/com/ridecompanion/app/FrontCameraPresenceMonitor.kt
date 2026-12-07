package com.ridecompanion.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.FaceDetector
import android.media.Image
import android.graphics.ImageFormat
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.WindowManager
import androidx.core.content.ContextCompat

/** Low-rate, on-device face-presence checks while the ad screensaver is visible. */
class FrontCameraPresenceMonitor(
    private val context: Context,
    private val onFaceDetected: () -> Unit,
) {
    @Volatile private var active = false
    @Volatile private var released = false

    // Camera state is touched only on cameraHandler's thread. Keeping that thread
    // alive across pause/resume prevents a second camera open racing the first close.
    private var worker: HandlerThread? = null
    private var cameraHandler: Handler? = null
    private var opening = false
    private var closing = false
    private var camera: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var imageReader: ImageReader? = null
    private var request: CaptureRequest? = null
    private var sensorOrientation = 0

    private var inputWidth = 0
    private var inputHeight = 0
    private var outputWidth = 0
    private var outputHeight = 0
    private var bufferRotation = -1
    private var sampleWidth = 0
    private var sampleHeight = 0
    private var facePixels: IntArray? = null
    private var faceBitmap: Bitmap? = null
    private var faceDetector: FaceDetector? = null
    private val faces = arrayOfNulls<FaceDetector.Face>(1)

    private val captureFrame = object : Runnable {
        override fun run() {
            if (!active || released) return
            val currentSession = session
            val currentRequest = request
            if (currentSession != null && currentRequest != null) {
                try {
                    currentSession.capture(currentRequest, null, cameraHandler)
                } catch (_: Exception) {
                    active = false
                    closeCameraResources()
                    return
                }
            }
            cameraHandler?.postDelayed(this, FRAME_INTERVAL_MS)
        }
    }

    fun start() {
        if (active || released || ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) != PackageManager.PERMISSION_GRANTED
        ) return

        active = true
        val handler = ensureWorker() ?: run { active = false; return }
        handler.post { maybeOpenCamera() }
    }

    /** Stop sampling but keep the serial worker reusable for the next resume. */
    fun stop() {
        active = false
        cameraHandler?.post { closeCameraResources() }
    }

    /** Permanently release this monitor. Safe to call repeatedly. */
    fun release() {
        active = false
        released = true
        val handler = cameraHandler
        if (handler == null) return
        handler.post {
            closeCameraResources()
            quitWorkerIfIdle()
        }
    }

    @Synchronized
    private fun ensureWorker(): Handler? {
        if (released) return null
        cameraHandler?.let { return it }
        val thread = HandlerThread("ride-presence-camera")
        thread.start()
        worker = thread
        return Handler(thread.looper).also { cameraHandler = it }
    }

    private fun maybeOpenCamera() {
        if (!active || released || opening || closing || camera != null || imageReader != null) return
        try {
            val manager = context.getSystemService(CameraManager::class.java) ?: return abortOpen()
            val cameraId = manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_FRONT
            } ?: return abortOpen()
            val characteristics = manager.getCameraCharacteristics(cameraId)
            sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
            val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP) ?: return abortOpen()
            val size = map.getOutputSizes(ImageFormat.YUV_420_888)
                ?.filter { it.width <= MAX_WIDTH && it.height <= MAX_HEIGHT && it.width % 2 == 0 && it.height % 2 == 0 }
                ?.maxByOrNull { it.width * it.height }
                ?: map.getOutputSizes(ImageFormat.YUV_420_888)
                    ?.filter { it.width % 2 == 0 && it.height % 2 == 0 }
                    ?.minByOrNull { it.width * it.height }
                ?: return abortOpen()

            val reader = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 2)
            imageReader = reader
            reader.setOnImageAvailableListener({ source -> processAvailableImage(source) }, cameraHandler)
            opening = true
            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(device: CameraDevice) {
                    opening = false
                    camera = device
                    if (!active || released) {
                        closeCameraResources()
                        return
                    }
                    val currentReader = imageReader ?: run {
                        closeCameraResources()
                        return
                    }
                    try {
                        device.createCaptureSession(
                            listOf(currentReader.surface),
                            object : CameraCaptureSession.StateCallback() {
                                override fun onConfigured(configured: CameraCaptureSession) {
                                    if (!active || released || camera !== device || imageReader !== currentReader) {
                                        configured.close()
                                        closeCameraResources()
                                        return
                                    }
                                    session = configured
                                    try {
                                        val builder = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                            addTarget(currentReader.surface)
                                            set(CaptureRequest.CONTROL_MODE, CameraMetadataCompat.CONTROL_MODE_AUTO)
                                            set(CaptureRequest.FLASH_MODE, CameraMetadataCompat.FLASH_MODE_OFF)
                                        }
                                        request = builder.build()
                                        cameraHandler?.post(captureFrame)
                                    } catch (_: Exception) {
                                        active = false
                                        closeCameraResources()
                                    }
                                }

                                override fun onConfigureFailed(failed: CameraCaptureSession) {
                                    failed.close()
                                    active = false
                                    closeCameraResources()
                                }
                            },
                            cameraHandler,
                        )
                    } catch (_: Exception) {
                        active = false
                        closeCameraResources()
                    }
                }

                override fun onDisconnected(device: CameraDevice) {
                    opening = false
                    active = false
                    if (camera == null) camera = device
                    closeCameraResources()
                }

                override fun onError(device: CameraDevice, error: Int) {
                    opening = false
                    active = false
                    if (camera == null) camera = device
                    closeCameraResources()
                }

                override fun onClosed(device: CameraDevice) {
                    if (camera === device) camera = null
                    closing = false
                    session = null
                    request = null
                    closeReaderAndFaceBuffers()
                    if (active && !released) maybeOpenCamera() else quitWorkerIfIdle()
                }
            }, cameraHandler)
        } catch (_: SecurityException) {
            abortOpen()
        } catch (_: Exception) {
            abortOpen()
        }
    }

    private fun abortOpen() {
        opening = false
        active = false
        closeCameraResources()
    }

    private fun processAvailableImage(source: ImageReader) {
        val image = try {
            source.acquireLatestImage()
        } catch (_: Exception) {
            null
        } ?: return
        try {
            if (active && !released && source === imageReader && hasFace(image) && active && !released) {
                active = false
                try {
                    onFaceDetected()
                } finally {
                    closeCameraResources()
                }
            }
        } catch (_: Exception) {
            // Ignore malformed frames and let the next low-rate sample retry.
        } finally {
            image.close()
        }
    }

    /** Convert the small YUV frame directly into a reusable RGB_565 bitmap. */
    private fun hasFace(image: Image): Boolean {
        val width = image.width
        val height = image.height
        val rotation = clockwiseFrameRotation()
        ensureFaceBuffers(width, height, rotation)
        val pixels = facePixels ?: return false
        val target = faceBitmap ?: return false
        val detector = faceDetector ?: return false
        val planes = image.planes
        if (planes.size < 3) return false
        val yBuffer = planes[0].buffer
        val uBuffer = planes[1].buffer
        val vBuffer = planes[2].buffer
        val yBase = yBuffer.position()
        val uBase = uBuffer.position()
        val vBase = vBuffer.position()
        val yRowStride = planes[0].rowStride
        val uRowStride = planes[1].rowStride
        val vRowStride = planes[2].rowStride
        val uPixelStride = planes[1].pixelStride
        val vPixelStride = planes[2].pixelStride
        // Some camera drivers provide no small YUV stream. Sample directly
        // from that buffer so face detection still has a fixed work budget.
        for (row in 0 until sampleHeight) {
            val sourceRow = row * height / sampleHeight
            val yRow = yBase + sourceRow * yRowStride
            val chromaRow = sourceRow / 2
            val uRow = uBase + chromaRow * uRowStride
            val vRow = vBase + chromaRow * vRowStride
            for (column in 0 until sampleWidth) {
                val sourceColumn = column * width / sampleWidth
                val luma = (yBuffer.get(yRow + sourceColumn).toInt() and 0xFF) - 16
                val u = (uBuffer.get(uRow + sourceColumn / 2 * uPixelStride).toInt() and 0xFF) - 128
                val v = (vBuffer.get(vRow + sourceColumn / 2 * vPixelStride).toInt() and 0xFF) - 128
                val c = luma.coerceAtLeast(0)
                val red = ((298 * c + 409 * v + 128) shr 8).coerceIn(0, 255)
                val green = ((298 * c - 100 * u - 208 * v + 128) shr 8).coerceIn(0, 255)
                val blue = ((298 * c + 516 * u + 128) shr 8).coerceIn(0, 255)
                val destination = when (rotation) {
                    90 -> (column * outputWidth) + (sampleHeight - 1 - row)
                    180 -> (sampleHeight - 1 - row) * outputWidth + (sampleWidth - 1 - column)
                    270 -> (sampleWidth - 1 - column) * outputWidth + row
                    else -> row * outputWidth + column
                }
                pixels[destination] = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
            }
        }

        target.setPixels(pixels, 0, outputWidth, 0, 0, outputWidth, outputHeight)
        faces[0] = null
        if (detector.findFaces(target, faces) <= 0) return false
        return faces[0]?.let {
            it.confidence() >= MIN_FACE_CONFIDENCE && it.eyesDistance() >= MIN_EYE_DISTANCE
        } == true
    }

    @Suppress("DEPRECATION")
    private fun clockwiseFrameRotation(): Int {
        val displayRotation = (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        val displayDegrees = when (displayRotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        // Front-camera relative rotation is counterclockwise. Our pixel-index
        // mapping below rotates clockwise, so reverse it. Recheck each sampled
        // frame because a 180-degree display turn need not recreate the Activity.
        // https://developer.android.com/media/camera/camera2/camera-preview#orientation_calculation
        return (displayDegrees - sensorOrientation + 360) % 360
    }

    private fun ensureFaceBuffers(width: Int, height: Int, rotation: Int) {
        if (inputWidth == width && inputHeight == height && bufferRotation == rotation &&
            faceBitmap != null && faceDetector != null) return
        closeFaceBuffers()
        inputWidth = width
        inputHeight = height
        bufferRotation = rotation
        val sampleScale = maxOf(1.0, width.toDouble() / MAX_WIDTH, height.toDouble() / MAX_HEIGHT)
        sampleWidth = ((width / sampleScale).toInt() / 2 * 2).coerceAtLeast(2)
        sampleHeight = ((height / sampleScale).toInt() / 2 * 2).coerceAtLeast(2)
        val swap = rotation == 90 || rotation == 270
        outputWidth = if (swap) sampleHeight else sampleWidth
        outputHeight = if (swap) sampleWidth else sampleHeight
        facePixels = IntArray(outputWidth * outputHeight)
        faceBitmap = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.RGB_565)
        faceDetector = FaceDetector(outputWidth, outputHeight, 1)
    }

    /** Called only on the camera worker. A pending open is resolved by its callback. */
    private fun closeCameraResources() {
        cameraHandler?.removeCallbacks(captureFrame)
        runCatching { session?.stopRepeating() }
        runCatching { session?.abortCaptures() }
        runCatching { session?.close() }
        session = null
        request = null

        val device = camera
        if (device != null) {
            if (!closing) {
                closing = true
                runCatching { device.close() }
            }
            return
        }
        if (opening) return
        closeReaderAndFaceBuffers()
        if (active && !released) maybeOpenCamera() else quitWorkerIfIdle()
    }

    private fun closeReaderAndFaceBuffers() {
        imageReader?.let { reader ->
            runCatching { reader.setOnImageAvailableListener(null, null) }
            runCatching { reader.close() }
        }
        imageReader = null
        closeFaceBuffers()
    }

    private fun closeFaceBuffers() {
        runCatching { faceBitmap?.recycle() }
        faceBitmap = null
        facePixels = null
        faceDetector = null
        inputWidth = 0
        inputHeight = 0
        outputWidth = 0
        outputHeight = 0
        bufferRotation = -1
        sampleWidth = 0
        sampleHeight = 0
        faces[0] = null
    }

    private fun quitWorkerIfIdle() {
        if (!released || opening || closing || camera != null) return
        closeReaderAndFaceBuffers()
        worker?.quitSafely()
        worker = null
        cameraHandler = null
    }

    companion object {
        private const val FRAME_INTERVAL_MS = 3_000L
        private const val MAX_WIDTH = 320
        private const val MAX_HEIGHT = 240
        private const val MIN_FACE_CONFIDENCE = 0.40f
        private const val MIN_EYE_DISTANCE = 8f
    }

    private object CameraMetadataCompat {
        const val CONTROL_MODE_AUTO = 1
        const val FLASH_MODE_OFF = 0
    }
}
