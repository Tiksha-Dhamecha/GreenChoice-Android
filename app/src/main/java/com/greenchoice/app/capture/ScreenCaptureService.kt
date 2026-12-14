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
        const val EXTRA_TITLE = "title"
        const val EXTRA_MODE = "mode"
        const val MODE_ONE_SHOT = "one_shot"
        const val MODE_SCROLL = "scroll"
        const val ACTION_FINISH_SCROLL = "com.greenchoice.app.FINISH_SCROLL"
        private const val MAX_SCREENS = 5
        const val ACTION_TRACK = "com.greenchoice.app.TRACK"
        const val ACTION_STOP_TRACK = "com.greenchoice.app.STOP_TRACK"
        const val EXTRA_SCREEN = "screen"
        const val EXTRA_LINE_IDS = "line_ids"

        fun start(context: Context, resultCode: Int, data: Intent, mode: String = MODE_ONE_SHOT) {
            context.startForegroundService(
                Intent(context, ScreenCaptureService::class.java)
                    .putExtra(EXTRA_RESULT_CODE, resultCode)
                    .putExtra(EXTRA_DATA, data)
                    .putExtra(EXTRA_MODE, mode)
            )
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var finished = false
    private var displayStartedAt = 0L
        // Scroll session state
    private var scrolling = false
    private var held: Image? = null
    private var pending = false
    private var quiet = 0
    private var ocrBusy = false
    private var finishRetried = false
    private var scrollStartedAt = 0L
    private var lastKeyAt = 0L
        // Live highlight state
    private var tracking = false
    private var targets: List<String> = emptyList()
    private var anchorKey = ""
    private var otherKeys: List<String> = emptyList()
    private var highlighted = false
    private var lastRect: IntArray? = null
    private var lastHighlightAt = 0L
    private var titleTokens: Set<String> = emptySet()
    private val noiseWords = setOf("assured", "new", "get", "hot", "deal", "ad", "by", "dec", "the", "and", "with", "for", "of", "in")
    private var moving = 0
    private val screenLines = ArrayList<ArrayList<String>>()
    private val screenBoxes = ArrayList<IntArray>()
    private val seenKeys = HashSet<String>()
    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!scrolling && !tracking) return
            pollFrame()
            handler.postDelayed(this, 400)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
    // override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    //     when (intent?.action) {
    //         ACTION_FINISH_SCROLL -> {
    //             if (scrolling) finishScroll() else if (!tracking) stopSelf()
    //             return START_NOT_STICKY
    //         }
    //         ACTION_TRACK -> {
    //             startTracking(intent?.getStringExtra(EXTRA_TITLE).orEmpty())
    //             return START_NOT_STICKY
    //         }
    //         ACTION_STOP_TRACK -> {
    //             stopTracking(false)
    //             return START_NOT_STICKY
    //         }
    //     }
    //     try {
    //         startAsForeground()
    //     } catch (e: Exception) {
    //         sendFailure("Could not start screen capture: ${e.message}")
    //         stopSelf()
    //         return START_NOT_STICKY
    //     }

    //     val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
    //     val data = intent?.let { IntentCompat.getParcelableExtra(it, EXTRA_DATA, Intent::class.java) }
    //     if (data == null) {
    //         fail("Screen capture was not approved")
    //         return START_NOT_STICKY
    //     }

    //     // Hide the floating button and panel first so they are not in the screenshot
    //     sendToOverlay(FloatingAssistantService.ACTION_HIDE_FOR_CAPTURE)
    //     if (intent?.getStringExtra(EXTRA_MODE) == MODE_SCROLL) {
    //         handler.postDelayed({ startScroll(resultCode, data) }, 700)
    //         return START_NOT_STICKY
    //     }
    //     handler.postDelayed({ startCapture(resultCode, data) }, 700)
    //     handler.postDelayed({ if (!finished) fail("No usable screen image arrived in time") }, 10_000)
    //     return START_NOT_STICKY
    // }
        override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        when (intent?.action) {

            ACTION_FINISH_SCROLL -> {
                if (scrolling) {
                    finishScroll()
                } else if (!tracking) {
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_TRACK -> {
                val title = intent
                    ?.getStringExtra(EXTRA_TITLE)
                    .orEmpty()

                startTracking(title)
                return START_NOT_STICKY
            }

            ACTION_STOP_TRACK -> {
                stopTracking(false)
                return START_NOT_STICKY
            }
        }

        try {
            startAsForeground()
        } catch (e: Exception) {
            sendFailure(
                "Could not start screen capture: ${e.message}"
            )
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(
            EXTRA_RESULT_CODE,
            0
        ) ?: 0

        val data = intent?.let {
            IntentCompat.getParcelableExtra(
                it,
                EXTRA_DATA,
                Intent::class.java
            )
        }

        if (data == null) {
            fail("Screen capture was not approved")
            return START_NOT_STICKY
        }

        sendToOverlay(
            FloatingAssistantService.ACTION_HIDE_FOR_CAPTURE
        )

        if (intent?.getStringExtra(EXTRA_MODE) == MODE_SCROLL) {
            handler.postDelayed({
                startScroll(resultCode, data)
            }, 700L)

            return START_NOT_STICKY
        }

        handler.postDelayed({
            startCapture(resultCode, data)
        }, 700L)

        handler.postDelayed({
            if (!finished) {
                fail("No usable screen image arrived in time")
            }
        }, 10_000L)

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
                    // saveDebugFrame(bitmap)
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
        // saveDebugFrame(bitmap)
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                Log.d("GCCapture", "frame ${bitmap.width}x${bitmap.height}, OCR chars=${result.text.length}")
                val text = result.text.trim().take(4000)
                if (text.length < 20) {
                    sendFailure("No readable text found on the screen")
                } else {
                    // Also send each line of text with its position (used to highlight a product)
                    val lines = result.textBlocks.flatMap { it.lines }
                        .filter { it.boundingBox != null }.take(150)
                    val boxes = IntArray(lines.size * 4)
                    lines.forEachIndexed { i, line ->
                        val b = line.boundingBox!!
                        boxes[i * 4] = b.left
                        boxes[i * 4 + 1] = b.top
                        boxes[i * 4 + 2] = b.right
                        boxes[i * 4 + 3] = b.bottom
                    }
                    sendToOverlay(FloatingAssistantService.ACTION_CAPTURE_TEXT) {
                        it.putExtra(FloatingAssistantService.EXTRA_TEXT, text)
                        it.putStringArrayListExtra(
                            FloatingAssistantService.EXTRA_LINES, ArrayList(lines.map { l -> l.text })
                        )
                        it.putExtra(FloatingAssistantService.EXTRA_BOXES, boxes)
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
    // private fun saveDebugFrame(bitmap: Bitmap) {
    //     try {
    //         File(cacheDir, "last_capture.png").outputStream().use {
    //             bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
    //         }
    //     } catch (e: Exception) {
    //         Log.w("GCCapture", "could not save frame: ${e.message}")
    //     }
    // }
    // ── Scroll session ────────────────────────────────────────────

    private fun screenSize(): Pair<Int, Int> {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }
    }

    private fun startScroll(resultCode: Int, data: Intent) {
        try {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mp = mpm.getMediaProjection(resultCode, data)
                ?: throw IllegalStateException("screen capture permission was not accepted")
            projection = mp
            // If the user stops sharing from the status bar, finish with what we have
            mp.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    handler.post { if (scrolling) finishScroll() else if (tracking) stopTracking(true) }
                }
            }, handler)

            val (w, h) = screenSize()
            val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
            reader = r
            scrollStartedAt = SystemClock.uptimeMillis()
            lastKeyAt = scrollStartedAt
            display = mp.createVirtualDisplay(
                "greenchoice-scroll", w, h, resources.displayMetrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, handler
            )
            scrolling = true
            sendToOverlay(FloatingAssistantService.ACTION_SCROLL_PROGRESS) {
                it.putExtra(FloatingAssistantService.EXTRA_COUNT, 0)
            }
            handler.post(pollRunnable)
            handler.postDelayed({ if (scrolling) finishScroll() }, 90_000)
        } catch (e: Exception) {
            fail("Could not start capture: ${e.message}")
        }
    }

    /** Runs every 400 ms. "No new frame for ~1 second" means the screen has settled. */
        private fun pollFrame() {
        val r = reader ?: return
        val image = try { r.acquireLatestImage() } catch (e: Exception) { null }
        if (image != null) {
            held?.close()
            held = image
            quiet = 0
            pending = true
            moving++
        } else {
            quiet++
            moving = 0
        }
        val now = SystemClock.uptimeMillis()
        // The user is scrolling again: the box would be in the wrong place
        if (tracking && highlighted && moving >= 3 && now - lastHighlightAt > 1500) {
            highlighted = false
            sendToOverlay(FloatingAssistantService.ACTION_HIGHLIGHT_CLEAR)
        }
        if (now - scrollStartedAt < 900) return
        val settled = pending && quiet >= 2
        val stale = pending && now - lastKeyAt > 2500   // fallback for screens that never settle
        if (!(settled || stale) || ocrBusy) return
        if (scrolling && screenLines.size < MAX_SCREENS) {
            val bitmap = toBitmap(held ?: return)
            pending = false
            lastKeyAt = now
            if (!looksBlank(bitmap)) readScreen(bitmap)
        } else if (!scrolling && tracking && targets.isNotEmpty()) {
            val bitmap = toBitmap(held ?: return)
            pending = false
            lastKeyAt = now
            if (!looksBlank(bitmap)) trackFrame(bitmap)
        }
    }

    private fun readScreen(bitmap: Bitmap) {
        ocrBusy = true
        val bannerTop = bitmap.height - (80 * resources.displayMetrics.density).toInt()
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val lines = ArrayList<String>()
                val boxes = ArrayList<Int>()
                for (line in result.textBlocks.flatMap { it.lines }) {
                    val b = line.boundingBox ?: continue
                    val t = line.text.trim()
                    if (b.bottom > bannerTop) continue                              // our own banner
                    if (t.length < 10 || t.count { it.isLetter() } < 5) continue    // prices, ratings, badges
                    val key = t.lowercase().filter { it.isLetterOrDigit() }
                    if (!seenKeys.add(key)) continue                                // already on an earlier screen
                    lines.add(t)
                    boxes.addAll(listOf(b.left, b.top, b.right, b.bottom))
                    if (lines.size >= 60) break
                }
                Log.d("GCScroll", "screen ${screenLines.size + 1}: kept ${lines.size} lines")
                if (lines.size >= 3) {
                    screenLines.add(lines)
                    screenBoxes.add(boxes.toIntArray())
                    sendToOverlay(FloatingAssistantService.ACTION_SCROLL_PROGRESS) {
                        it.putExtra(FloatingAssistantService.EXTRA_COUNT, screenLines.size)
                    }
                }
                ocrBusy = false
            }
            .addOnFailureListener { ocrBusy = false }
    }

    private fun finishScroll() {
        if (ocrBusy && !finishRetried) {   // let a screen that is being read finish first
            finishRetried = true
            handler.postDelayed({ finishScroll() }, 600)
            return
        }
        scrolling = false
        if (screenLines.isEmpty()) {
            handler.removeCallbacks(pollRunnable)
            releaseCapture()
            sendFailure("I couldn't read any screens. Scroll a little and try again.")
            end()
            return
        }
        // Keep capturing so the winner can be highlighted when it scrolls into view
        tracking = true
        handler.postDelayed({ if (tracking) stopTracking(true) }, 120_000)   // safety net
        sendToOverlay(FloatingAssistantService.ACTION_SCROLL_DONE) { out ->
            out.putExtra(FloatingAssistantService.EXTRA_COUNT, screenLines.size)
            screenLines.forEachIndexed { n, lines ->
                out.putStringArrayListExtra("lines_$n", lines)
                out.putExtra("boxes_$n", screenBoxes[n])
            }
        }
    }
        // ── Live highlight ────────────────────────────────────────────

    private fun normalise(t: String) = t.lowercase().filter { it.isLetterOrDigit() }

    private fun similar(a: String, b: String): Boolean {
        if (a == b) return true
        val shortLen = minOf(a.length, b.length)
        if (shortLen >= 10 && (a.contains(b) || b.contains(a))) return true
        if (shortLen < 8 || maxOf(a.length, b.length) > 160) return false
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(
                    prev[j] + 1, cur[j - 1] + 1,
                    prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
                )
            }
            prev = cur
        }
        return prev[b.length] <= maxOf(a.length, b.length) * 0.15
    }

    private fun moved(r: IntArray): Boolean {
        val o = lastRect ?: return true
        return (0..3).any { Math.abs(r[it] - o[it]) > 24 }
    }

    /** `screen` is 1-based, as returned by the backend; lineIds are ids on that screen. */
    // private fun startTracking(screen: Int, lineIds: IntArray) {
    //     val lines = screenLines.getOrNull(screen - 1)
    //     val texts = lineIds.toList().mapNotNull { lines?.getOrNull(it) }
    //         .map { normalise(it) }.filter { it.length >= 8 }
    //     if (texts.isEmpty()) {
    //         stopTracking(true)
    //         return
    //     }
    //     anchorKey = texts.maxByOrNull { it.length }!!
    //     otherKeys = texts.filter { it != anchorKey }
    //     targets = texts
    //     tracking = true
    //     pending = false
    //     highlighted = false
    //     lastKeyAt = SystemClock.uptimeMillis()
    // }

    private fun stopTracking(notify: Boolean) {
        tracking = false
        targets = emptyList()
        handler.removeCallbacks(pollRunnable)
        if (notify) sendToOverlay(FloatingAssistantService.ACTION_TRACK_ENDED)
        releaseCapture()
        end()
    }

    // private fun trackFrame(bitmap: Bitmap) {
    //     ocrBusy = true
    //     val density = resources.displayMetrics.density
    //     val bannerTop = bitmap.height - (80 * density).toInt()
    //     TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    //         .process(InputImage.fromBitmap(bitmap, 0))
    //         .addOnSuccessListener { result ->
    //             val visible = result.textBlocks.flatMap { it.lines }
    //                 .filter { it.boundingBox != null && it.boundingBox!!.bottom <= bannerTop }
    //             val anchor = visible.firstOrNull { similar(normalise(it.text), anchorKey) }
    //             if (tracking) {
    //                 if (anchor != null) {
    //                     val ab = anchor.boundingBox!!
    //                     var left = ab.left
    //                     var top = ab.top
    //                     var right = ab.right
    //                     var bottom = ab.bottom
    //                     for (l in visible) {
    //                         if (l === anchor) continue
    //                         val b = l.boundingBox!!
    //                         val key = normalise(l.text)
    //                         val near = Math.abs(b.centerY() - ab.centerY()) < 150 * density &&
    //                             Math.abs(b.left - ab.left) < 120 * density
    //                         if (near && key.length >= 8 && otherKeys.any { similar(key, it) }) {
    //                             left = minOf(left, b.left)
    //                             top = minOf(top, b.top)
    //                             right = maxOf(right, b.right)
    //                             bottom = maxOf(bottom, b.bottom)
    //                         }
    //                     }
    //                     val rect = intArrayOf(left, top, right, bottom)
    //                     if (!highlighted || moved(rect)) {
    //                         highlighted = true
    //                         lastRect = rect
    //                         lastHighlightAt = SystemClock.uptimeMillis()
    //                         sendToOverlay(FloatingAssistantService.ACTION_HIGHLIGHT) {
    //                             it.putExtra(FloatingAssistantService.EXTRA_RECT, rect)
    //                         }
    //                     }
    //                 } else if (highlighted) {
    //                     highlighted = false
    //                     sendToOverlay(FloatingAssistantService.ACTION_HIGHLIGHT_CLEAR)
    //                 }
    //             }
    //             ocrBusy = false
    //         }
    //         .addOnFailureListener { ocrBusy = false }
    // }

        private fun tokens(t: String): Set<String> =
        t.lowercase().split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in noiseWords }.toSet()

    private fun startTracking(title: String) {
        val words = tokens(title)
        if (words.size < 3) {
            stopTracking(true)
            return
        }
        titleTokens = words
        targets = listOf(title)
        tracking = true
        pending = false
        highlighted = false
        lastKeyAt = SystemClock.uptimeMillis()
    }

    private fun trackFrame(bitmap: Bitmap) {
        ocrBusy = true
        val density = resources.displayMetrics.density
        val bannerTop = bitmap.height - (80 * density).toInt()
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                val visible = result.textBlocks.flatMap { it.lines }
                    .filter { it.boundingBox != null && it.boundingBox!!.bottom <= bannerTop }
                // For each line: how many of its words are in the winner's name, and what share of the line that is
                val scored = visible.map { line ->
                    val words = tokens(line.text)
                    val hits = words.count { it in titleTokens }
                    Triple(line, hits, if (words.isEmpty()) 0.0 else hits.toDouble() / words.size)
                }
                val anchor = scored.filter { it.second >= 3 && it.third >= 0.8 }
                    .maxByOrNull { it.second }?.first
                Log.d("GCTrack", "visible=${visible.size} anchor=${anchor?.text}")
                if (tracking) {
                    if (anchor != null) {
                        val ab = anchor.boundingBox!!
                        var left = ab.left
                        var top = ab.top
                        var right = ab.right
                        var bottom = ab.bottom
                        for ((line, hits, share) in scored) {
                            if (line === anchor || hits < 2 || share < 0.8) continue
                            val b = line.boundingBox!!
                            val near = Math.abs(b.centerY() - ab.centerY()) < 150 * density &&
                                Math.abs(b.left - ab.left) < 120 * density
                            if (near) {
                                left = minOf(left, b.left)
                                top = minOf(top, b.top)
                                right = maxOf(right, b.right)
                                bottom = maxOf(bottom, b.bottom)
                            }
                        }
                        val rect = intArrayOf(left, top, right, bottom)
                        if (!highlighted || moved(rect)) {
                            highlighted = true
                            lastRect = rect
                            lastHighlightAt = SystemClock.uptimeMillis()
                            sendToOverlay(FloatingAssistantService.ACTION_HIGHLIGHT) {
                                it.putExtra(FloatingAssistantService.EXTRA_RECT, rect)
                            }
                        }
                    } else if (highlighted) {
                        highlighted = false
                        sendToOverlay(FloatingAssistantService.ACTION_HIGHLIGHT_CLEAR)
                    }
                }
                ocrBusy = false
            }
            .addOnFailureListener { ocrBusy = false }
    }
    private fun releaseCapture() {
        held?.close(); held = null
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