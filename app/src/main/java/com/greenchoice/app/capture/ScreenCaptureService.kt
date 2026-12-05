package com.greenchoice.app.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.IntentCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.greenchoice.app.service.FloatingAssistantService
import android.os.SystemClock
import android.util.Log
import java.io.File

class ScreenCaptureService : Service() {

    companion object {
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_DATA = "data"
        private const val CHANNEL_ID = "greenchoice_capture"
        private const val NOTIFICATION_ID = 4102

        fun start(context: Context, resultCode: Int, data: Intent) {
            context.startForegroundService(
                Intent(context, ScreenCaptureService::class.java)
                    .putExtra(EXTRA_RESULT_CODE, resultCode)
                    .putExtra(EXTRA_DATA, data)
            )
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var finished = false
    private var displayStartedAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            startAsForeground()
        } catch (e: Exception) {
            sendFailure("Could not start screen capture: ${e.message}")
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = intent?.let { IntentCompat.getParcelableExtra(it, EXTRA_DATA, Intent::class.java) }
        if (data == null) {
            fail("Screen capture was not approved")
            return START_NOT_STICKY
        }

        // Hide the floating button and panel first so they are not in the screenshot
        sendToOverlay(FloatingAssistantService.ACTION_HIDE_FOR_CAPTURE)
        handler.postDelayed({ startCapture(resultCode, data) }, 700)
                handler.postDelayed({ if (!finished) fail("No usable screen image arrived in time") }, 10_000)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        releaseCapture()
        super.onDestroy()
    }

    private fun startAsForeground() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Screen capture", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("GreenChoice")
            .setContentText("Reading the product on your screen…")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startCapture(resultCode: Int, data: Intent) {
        if (finished) return
        try {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mp = mpm.getMediaProjection(resultCode, data)
                ?: throw IllegalStateException("screen capture permission was not accepted")
            projection = mp
            // Android 14+ requires a callback to be registered before creating the display
            mp.registerCallback(object : MediaProjection.Callback() {}, handler)

            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val w: Int
            val h: Int
            if (Build.VERSION.SDK_INT >= 30) {
                val bounds = wm.maximumWindowMetrics.bounds
                w = bounds.width(); h = bounds.height()
            } else {
                val m = DisplayMetrics()
                @Suppress("DEPRECATION")
                wm.defaultDisplay.getRealMetrics(m)
                w = m.widthPixels; h = m.heightPixels
            }

            val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
            reader = r
            r.setOnImageAvailableListener({ rd ->
                if (finished) return@setOnImageAvailableListener
                val image = rd.acquireLatestImage() ?: return@setOnImageAvailableListener
                val bitmap = try { toBitmap(image) } finally { image.close() }
                // Ignore the first frames and any all-black frame: wait for real content
                if (SystemClock.uptimeMillis() - displayStartedAt < 600 || looksBlank(bitmap)) {
                    saveDebugFrame(bitmap)
                    return@setOnImageAvailableListener
                }
                finished = true
                releaseCapture()   // stop sharing the screen as soon as we have one frame
                recognize(bitmap)
            }, handler)
            displayStartedAt = SystemClock.uptimeMillis()
            display = mp.createVirtualDisplay(
                "greenchoice-capture", w, h, resources.displayMetrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, handler
            )
        } catch (e: Exception) {
            fail("Could not start capture: ${e.message}")
        }
    }

    private fun toBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val rowPadding = plane.rowStride - plane.pixelStride * image.width
        val wide = Bitmap.createBitmap(
            image.width + rowPadding / plane.pixelStride, image.height, Bitmap.Config.ARGB_8888
        )
        wide.copyPixelsFromBuffer(plane.buffer)
        return if (rowPadding == 0) wide else Bitmap.createBitmap(wide, 0, 0, image.width, image.height)
    }

    private fun recognize(bitmap: Bitmap) {
        saveDebugFrame(bitmap)
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                Log.d("GCCapture", "frame ${bitmap.width}x${bitmap.height}, OCR chars=${result.text.length}")
                val text = result.text.trim().take(4000)
                if (text.length < 20) {
                    sendFailure("No readable text found on the screen")
                } else {
                    sendToOverlay(FloatingAssistantService.ACTION_CAPTURE_TEXT) {
                        it.putExtra(FloatingAssistantService.EXTRA_TEXT, text)
                    }
                }
                end()
            }
            .addOnFailureListener { e ->
                sendFailure("Text recognition failed: ${e.message}")
                end()
            }
    }
        /** True if the frame is (almost) entirely black: no real screen content yet. */
    private fun looksBlank(bmp: Bitmap): Boolean {
        val stepX = maxOf(1, bmp.width / 24)
        val stepY = maxOf(1, bmp.height / 48)
        var bright = 0
        var total = 0
        var y = 0
        while (y < bmp.height) {
            var x = 0
            while (x < bmp.width) {
                val p = bmp.getPixel(x, y)
                val sum = ((p shr 16) and 0xFF) + ((p shr 8) and 0xFF) + (p and 0xFF)
                if (sum > 30) bright++
                total++
                x += stepX
            }
            y += stepY
        }
        return bright < total / 20
    }

    /** Debug aid: keeps the last frame we received so we can see what the app actually got. */
    private fun saveDebugFrame(bitmap: Bitmap) {
        try {
            File(cacheDir, "last_capture.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        } catch (e: Exception) {
            Log.w("GCCapture", "could not save frame: ${e.message}")
        }
    }

    private fun releaseCapture() {
        display?.release(); display = null
        reader?.close(); reader = null
        projection?.stop(); projection = null
    }

    private fun fail(message: String) {
        finished = true
        releaseCapture()
        sendFailure(message)
        end()
    }

    private fun end() {
        handler.removeCallbacksAndMessages(null)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun sendFailure(message: String) =
        sendToOverlay(FloatingAssistantService.ACTION_CAPTURE_FAILED) {
            it.putExtra(FloatingAssistantService.EXTRA_ERROR, message)
        }

    private fun sendToOverlay(action: String, extras: (Intent) -> Unit = {}) {
        val intent = Intent(this, FloatingAssistantService::class.java).setAction(action)
        extras(intent)
        startService(intent)
    }
}