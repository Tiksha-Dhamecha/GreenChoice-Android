package com.greenchoice.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.greenchoice.app.util.NotificationHelper
import com.greenchoice.app.util.ServiceStateManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import com.greenchoice.app.network.BackendClient
import com.greenchoice.app.capture.CaptureConsentActivity
import com.greenchoice.app.network.NoProductException
import android.graphics.Rect
import com.greenchoice.app.network.BestOnScreenClient
import com.greenchoice.app.network.NotEnoughProductsException
import com.greenchoice.app.network.RankedProduct
import com.greenchoice.app.network.ScreenLine
import com.greenchoice.app.capture.ScreenCaptureService
import com.greenchoice.app.data.PendingScanSave
import com.greenchoice.app.data.ProductIdentity
import com.greenchoice.app.data.ProductIdentityExtractor
import com.greenchoice.app.data.ScanHistoryRepository
import kotlinx.coroutines.runBlocking
import com.greenchoice.app.network.AnalysisResult

/**
 * Foreground service that displays a draggable floating GreenChoice leaf button
 * over other applications. Requires SYSTEM_ALERT_WINDOW permission.
 *
 * Usage:
 *   FloatingAssistantService.start(context)   // launch the floating button
 *   FloatingAssistantService.stop(context)    // dismiss the floating button
 */
class FloatingAssistantService : Service() {

    companion object {
        const val ACTION_STOP = "com.greenchoice.app.STOP_FLOATING_ASSISTANT"
                const val ACTION_HIDE_FOR_CAPTURE = "com.greenchoice.app.HIDE_FOR_CAPTURE"
        const val ACTION_CAPTURE_TEXT = "com.greenchoice.app.CAPTURE_TEXT"
        const val ACTION_CAPTURE_FAILED = "com.greenchoice.app.CAPTURE_FAILED"
        const val EXTRA_TEXT = "screen_text"
        const val EXTRA_ERROR = "error"
        const val EXTRA_LINES = "screen_lines"
        const val EXTRA_BOXES = "screen_boxes"
        const val ACTION_SCROLL_PROGRESS = "com.greenchoice.app.SCROLL_PROGRESS"
        const val ACTION_SCROLL_DONE = "com.greenchoice.app.SCROLL_DONE"
        const val EXTRA_COUNT = "count"
        const val ACTION_HIGHLIGHT = "com.greenchoice.app.HIGHLIGHT"
        const val ACTION_HIGHLIGHT_CLEAR = "com.greenchoice.app.HIGHLIGHT_CLEAR"
        const val ACTION_TRACK_ENDED = "com.greenchoice.app.TRACK_ENDED"
        const val EXTRA_RECT = "rect"

        fun reportCaptureFailed(context: Context, message: String) {
            context.startService(
                Intent(context, FloatingAssistantService::class.java)
                    .setAction(ACTION_CAPTURE_FAILED)
                    .putExtra(EXTRA_ERROR, message)
            )
        }
        val SHOPPING_PACKAGES = setOf(
            "in.amazon.mShop.android.shopping",
            "com.flipkart.android",
            "com.myntra.android",
            "com.meesho.supply",
            "com.android.chrome" //test only 
        )

        fun hasUsageAccess(context: Context): Boolean {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName
                )
            }
            return mode == AppOpsManager.MODE_ALLOWED
        }

        fun start(context: Context) {
            val intent = Intent(context, FloatingAssistantService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingAssistantService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private lateinit var windowManager: WindowManager
    private var floatingView: View? = null
    private var panelView: View? = null
    private var resultText: TextView? = null
    private var saveStatusText: TextView? = null
    private var retrySaveButton: TextView? = null
    private var captureBusy = false
    private var panelMessage: String? = null
    private var captureRetailer: String? = null
    private var pendingRetryScan: PendingScanSave? = null
    private var saveStatusMessage: String? = null
    private var saveStatusError = false
    private var isSavingRetry = false
    private enum class CaptureMode { ANALYSE, BEST , SCROLL , WHY}
    private var captureMode = CaptureMode.ANALYSE
    private var highlightView: View? = null
    private var bannerView: View? = null
    private var bannerText: TextView? = null
    private var pendingScreens: List<List<ScreenLine>>? = null
    private var lastAnalysis: AnalysisResult? = null
    private var lastAnalysisAt = 0L
    private val clearHighlight = Runnable { removeHighlight() }
    private val captureTimeout = Runnable {
        if (captureBusy) endCapture("Timed out waiting for screen capture")
    }
    private var isPanelVisible = false
    private val handler = Handler(Looper.getMainLooper())
    private var lastForegroundPackage: String? = null
    private var lastQueryTime = 0L
    private var lastX: Int? = null
    private var lastY: Int? = null
    private var tracking = false
    private var trackLabel = ""
    private var bannerButton: TextView? = null
    private val trackTimeout = Runnable { endTracking() }

    private val visibilityWatcher = object : Runnable {
        override fun run() {
            updateButtonVisibility()
            handler.postDelayed(this, 1000)
        }
    }

    // Deep Teal: #285C52
    private val deepTeal = AndroidColor.parseColor("#285C52")
    // Rich Mint: #B9D6C8
    private val richMint = AndroidColor.parseColor("#B9D6C8")
    // Ice Blue: #EAF0F4
    private val iceBlue = AndroidColor.parseColor("#EAF0F4")
    // Dark Text: #24343A
    private val darkText = AndroidColor.parseColor("#24343A")
    // Secondary Text: #71818A
    private val secondaryText = AndroidColor.parseColor("#71818A")
    // Pure White
    private val pureWhite = AndroidColor.parseColor("#FFFFFF")

    override fun onCreate() {
        super.onCreate()

        // Create the notification channel and start as foreground service
        NotificationHelper.createChannel(this)
        startForeground(
            NotificationHelper.NOTIFICATION_ID,
            NotificationHelper.buildForegroundNotification(this)
        )

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        handler.post(visibilityWatcher)
        ServiceStateManager.setRunning(this, true)
    }

        override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_HIDE_FOR_CAPTURE -> {
                removeHighlight()
                removePanel()
                removeFloatingButton()
            }
            ACTION_CAPTURE_TEXT -> {
                if (captureMode == CaptureMode.BEST) {
                    val lines = intent?.getStringArrayListExtra(EXTRA_LINES) ?: arrayListOf()
                    val boxes = intent?.getIntArrayExtra(EXTRA_BOXES) ?: IntArray(0)
                    findBestOnScreen(lines, boxes)
                } else {
                    analyseCapturedText(intent?.getStringExtra(EXTRA_TEXT).orEmpty())
                }
            }
            ACTION_CAPTURE_FAILED -> endCapture(intent?.getStringExtra(EXTRA_ERROR) ?: "Capture failed")
            ACTION_SCROLL_PROGRESS -> if (captureBusy && !tracking) showBanner(intent?.getIntExtra(EXTRA_COUNT, 0) ?: 0)
            ACTION_SCROLL_DONE -> {
                val count = intent?.getIntExtra(EXTRA_COUNT, 0) ?: 0
                val screens = (0 until count).map { n ->
                    val lines = intent?.getStringArrayListExtra("lines_$n") ?: arrayListOf()
                    val boxes = intent?.getIntArrayExtra("boxes_$n") ?: IntArray(0)
                    lines.mapIndexedNotNull { i, text ->
                        if (i * 4 + 3 >= boxes.size) null
                        else ScreenLine(i, boxes[i * 4], boxes[i * 4 + 1], text)
                    }
                }
                rankScrolled(screens)
            }
            ACTION_HIGHLIGHT -> {
                val r = intent?.getIntArrayExtra(EXTRA_RECT)
                if (tracking && r != null && r.size == 4) {
                    showHighlight(Rect(r[0], r[1], r[2], r[3]), trackLabel, autoHide = false)
                }
            }
            ACTION_HIGHLIGHT_CLEAR -> removeHighlight()
            ACTION_TRACK_ENDED -> endTracking(fromService = true)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(visibilityWatcher)
        removeFloatingButton()
        removeFloatingButton()
        removePanel()
        removeHighlight()
        removeBanner()
        ServiceStateManager.setRunning(this, false)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ─────────────────────────────────────────────────────────────────
    // Floating button
    // ─────────────────────────────────────────────────────────────────
    private fun updateButtonVisibility() {
        // Without Usage access we can't tell which app is open, so keep the old behaviour
        if (captureBusy) return
        val shouldShow = if (hasUsageAccess(this)) {
            val pkg = readForegroundPackage()
            pkg != null && pkg in SHOPPING_PACKAGES
        } else {
            true
        }

        if (shouldShow && floatingView == null) {
            addFloatingButton()
        } else if (!shouldShow && floatingView != null) {
            removeHighlight()
            removePanel()
            removeFloatingButton()
        }
    }

    private fun readForegroundPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val from = if (lastQueryTime == 0L) now - 10 * 60 * 1000 else lastQueryTime
        val events = usm.queryEvents(from, now)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION")
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                lastForegroundPackage = event.packageName
            }
        }
        lastQueryTime = now - 2000   // small overlap so no event is missed
        return lastForegroundPackage
    }
    private fun addFloatingButton() {
        val params = WindowManager.LayoutParams(
            dpToPx(60),
            dpToPx(60),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = lastX ?: dpToPx(20)
            y = lastY ?: dpToPx(100)
        }

        // Build the circular Deep Teal button with leaf emoji
        val button = buildCircleButton()

        // Drag + tap logic
        var initialX = 0; var initialY = 0
        var touchX = 0f; var touchY = 0f
        var isDragging = false

        button.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x; initialY = params.y
                    touchX = event.rawX; touchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (Math.abs(dx) > 8 || Math.abs(dy) > 8) isDragging = true
                    if (isDragging) {
                        params.x = initialX - dx
                        params.y = initialY - dy
                        lastX = params.x
                        lastY = params.y
                        windowManager.updateViewLayout(button, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        // Tap: toggle the quick-action panel
                         removeHighlight()
                        if (isPanelVisible) removePanel() else showPanel()
                    }
                    true
                }
                else -> false
            }
        }

        floatingView = button
        windowManager.addView(button, params)
    }

    private fun buildCircleButton(): View {
        val ctx = this

        // Circular container
        val frame = FrameLayout(ctx)
        val shapeDrawable = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(deepTeal)
            // Subtle shadow via stroke
            setStroke(2, AndroidColor.argb(60, 0, 0, 0))
        }
        frame.background = shapeDrawable
        frame.elevation = dpToPx(8).toFloat()

        // Leaf emoji label
        val label = TextView(ctx).apply {
            text = "\uD83C\uDF3F"   // 🌿
            textSize = 24f
            gravity = Gravity.CENTER
        }
        frame.addView(
            label,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        return frame
    }

    private fun removeFloatingButton() {
        floatingView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            floatingView = null
        }
    }

    // ─────────────────────────────────────────────────────────────────
    // Quick-action panel
    // ─────────────────────────────────────────────────────────────────

    private fun showPanel() {
        isPanelVisible = true

        val panelWidth = dpToPx(280)
        val panelHeight = WindowManager.LayoutParams.WRAP_CONTENT

        val params = WindowManager.LayoutParams(
            panelWidth,
            panelHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = dpToPx(16)
            y = dpToPx(170)
        }

        val panel = buildPanel()
        panelView = panel
        windowManager.addView(panel, params)
    }

    private fun buildPanel(): View {
        val ctx = this

        // Panel background (rounded white card)
        val container = FrameLayout(ctx)
        val bg = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            setColor(pureWhite)
            cornerRadius = dpToPx(18).toFloat()
            setStroke(1, AndroidColor.parseColor("#DCE5E9"))
        }
        container.background = bg
        container.elevation = dpToPx(12).toFloat()

        val inner = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dpToPx(16), dpToPx(14), dpToPx(16), dpToPx(14))
        }

        // Header row
        val headerRow = android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val headerIcon = TextView(ctx).apply {
            text = "\uD83C\uDF3F"
            textSize = 18f
        }
        val headerLabel = TextView(ctx).apply {
            text = "  GreenChoice Assistant"
            textSize = 13f
            setTextColor(deepTeal)
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeBtn = TextView(ctx).apply {
            text = "✕"
            textSize = 14f
            setTextColor(secondaryText)
            setPadding(dpToPx(8), 0, 0, 0)
            setOnClickListener { removePanel() }
        }
        headerRow.addView(headerIcon)
        headerRow.addView(headerLabel)
        headerRow.addView(closeBtn)
        inner.addView(headerRow)

        // Divider
        val divider = View(ctx).apply {
            setBackgroundColor(AndroidColor.parseColor("#DCE5E9"))
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                1
            ).also { it.setMargins(0, dpToPx(10), 0, dpToPx(10)) }
        }
        inner.addView(divider)

        // Disclaimer
        // val disclaimer = TextView(ctx).apply {
        //     text = "⚠\uFE0F Requires testing on physical device"
        //     textSize = 10f
        //     setTextColor(secondaryText)
        //     setPadding(0, 0, 0, dpToPx(8))
        // }
        // inner.addView(disclaimer)

        // Action buttons
        listOf(
            "analyse" to "\uD83D\uDD0D  Analyse this product",
            "why" to "\uD83C\uDF3F  Why this grade?",
            "find" to "♻\uFE0F  Find sustainable product",
        ).forEach { (key, label) ->
            val btn = TextView(ctx).apply {
                text = label
                textSize = 13f
                setTextColor(darkText)
                setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12))
                val btnBg = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                    setColor(iceBlue)
                    cornerRadius = dpToPx(12).toFloat()
                }
                background = btnBg
                setOnClickListener {
                    when (key) {
                        "analyse" -> beginCapture()
                        "why" -> showWhyGrade()
                        "find" -> beginCapture(CaptureMode.SCROLL)
                    }
                }
            }
            val lp = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dpToPx(8)) }
            btn.layoutParams = lp
            inner.addView(btn)
        }
        // Result area, filled in from the backend response
        val result = TextView(ctx).apply {
            textSize = 12f
            setTextColor(darkText)
            setPadding(0, dpToPx(4), 0, dpToPx(4))
            text = panelMessage ?: ""
            visibility = if (panelMessage != null) View.VISIBLE else View.GONE
        }
        resultText = result
        inner.addView(result)

        val saveStatus = TextView(ctx).apply {
            textSize = 11f
            setPadding(0, dpToPx(2), 0, dpToPx(2))
        }
        saveStatusText = saveStatus
        inner.addView(saveStatus)

        val retryBtn = TextView(ctx).apply {
            text = "Retry save"
            textSize = 12f
            setTextColor(pureWhite)
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(dpToPx(12), dpToPx(8), dpToPx(12), dpToPx(8))
            gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                setColor(deepTeal)
                cornerRadius = dpToPx(10).toFloat()
            }
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, dpToPx(4), 0, dpToPx(4)) }
            setOnClickListener { retryPendingSave() }
        }
        retrySaveButton = retryBtn
        inner.addView(retryBtn)
        updateSaveStatusViews()

        // // Note at bottom
        // val note = TextView(ctx).apply {
        //     text = "AI analysis requires screen capture (not yet active)"
        //     textSize = 10f
        //     setTextColor(secondaryText)
        //     setPadding(0, dpToPx(4), 0, 0)
        // }
        // inner.addView(note)

        container.addView(
            inner,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        return container
    }
    private fun runTestAnalysis() {
    val out = resultText ?: return
    out.visibility = View.VISIBLE
    out.text = "Analysing…"
    Thread {
        val result = BackendClient.analyze(
            title = "Go24 pexpo Stainless Steel Water Bottle Fererro Knight Black 1000ml",
            description = "Leakproof lid, BPA Free, Hot & Cold, food-grade stainless steel."
        )
        handler.post {
            if (panelView == null) return@post   // panel was closed while waiting
            out.text = result.fold(
                onSuccess = { r -> "Grade ${r.grade} · ${r.score}/10\n${r.explanation}" },
                onFailure = { e -> "Couldn't reach backend: ${e.message}" }
            )
        }
    }.start()
}
    // ── Screen-capture flow ───────────────────────────────────────

        private fun beginCapture(mode: CaptureMode = CaptureMode.ANALYSE) {
        if (captureBusy) return
        captureMode = mode
        if ((mode == CaptureMode.BEST || mode == CaptureMode.SCROLL) &&
            lastForegroundPackage == "in.amazon.mShop.android.shopping"
        ) {
            setPanelMessage("The Amazon app blocks screen capture on this phone. Open Amazon.in in Chrome to compare products.")
            return
        }
        if (mode == CaptureMode.WHY && lastForegroundPackage == "in.amazon.mShop.android.shopping") {
            setPanelMessage("The Amazon app blocks screen capture on this phone. Tap Share on the product page and choose GreenChoice.")
            return
        }
        val retry = pendingScreens
        if (mode == CaptureMode.SCROLL && retry != null) {
            rankScrolled(retry)   // same screens again after a failed request
            return
        }
        captureRetailer = if ((mode == CaptureMode.ANALYSE || mode == CaptureMode.WHY) && hasUsageAccess(this)) {
            ProductIdentityExtractor.fromPackageName(lastForegroundPackage)
        } else {
            null
        }
        clearSaveStatus()
        captureBusy = true
        setPanelMessage("Waiting for screen-capture permission…")
        handler.removeCallbacks(captureTimeout)
        handler.postDelayed(captureTimeout, if (mode == CaptureMode.SCROLL) 120_000 else 45_000)
        startActivity(
            Intent(this, CaptureConsentActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(
                    ScreenCaptureService.EXTRA_MODE,
                    if (mode == CaptureMode.SCROLL) ScreenCaptureService.MODE_SCROLL
                    else ScreenCaptureService.MODE_ONE_SHOT
                )
        )
    }

    private fun setPanelMessage(message: String?) {
        panelMessage = message
        resultText?.let {
            it.text = message ?: ""
            it.visibility = if (message != null) View.VISIBLE else View.GONE
        }
    }

    /** Ends the capture flow, brings the button back and shows `message` in the panel. */
    private fun endCapture(message: String) {
        removeBanner()
        handler.removeCallbacks(captureTimeout)
        captureBusy = false
        clearSaveStatus()
        panelMessage = message
        if (floatingView == null) addFloatingButton()
        removePanel()
        showPanel()
    }

    private fun clearSaveStatus() {
        pendingRetryScan = null
        saveStatusMessage = null
        saveStatusError = false
        isSavingRetry = false
        updateSaveStatusViews()
    }

    private fun updateSaveStatusViews() {
        saveStatusText?.let { tv ->
            val msg = saveStatusMessage
            tv.text = msg ?: ""
            tv.setTextColor(if (saveStatusError) AndroidColor.parseColor("#B45309") else deepTeal)
            tv.visibility = if (msg != null) View.VISIBLE else View.GONE
        }
        retrySaveButton?.visibility =
            if (saveStatusError && pendingRetryScan != null && !isSavingRetry) View.VISIBLE else View.GONE
    }

    private fun retryPendingSave() {
        val pending = pendingRetryScan ?: return
        if (isSavingRetry) return
        isSavingRetry = true
        saveStatusMessage = "Saving to History…"
        saveStatusError = false
        updateSaveStatusViews()
        Thread {
            val saveResult = runBlocking {
                ScanHistoryRepository.getInstance(applicationContext).saveScan(pending)
            }
            handler.post {
                isSavingRetry = false
                if (saveResult.isSuccess) {
                    pendingRetryScan = null
                    saveStatusMessage = "Saved to History"
                    saveStatusError = false
                } else {
                    pendingRetryScan = pending
                    saveStatusMessage = "Could not save to History"
                    saveStatusError = true
                }
                if (panelView != null) updateSaveStatusViews()
            }
        }.start()
    }

    private fun analyseCapturedText(text: String) {
        handler.removeCallbacks(captureTimeout)
        captureBusy = false
        clearSaveStatus()
        val retailerForScan = captureRetailer
        val showWhy = captureMode == CaptureMode.WHY
        panelMessage = "Read ${text.length} characters, analysing…"
        if (floatingView == null) addFloatingButton()
        removePanel()
        showPanel()
        Thread {
            val result = BackendClient.analyzeText(text)
            if (result.isSuccess) {
                val analysis = result.getOrThrow()
                val pending = PendingScanSave.fromAnalysis(
                    analysis = analysis,
                    identity = ProductIdentity(retailer = retailerForScan)
                )
                val saveResult = if (pending != null) {
                    runBlocking {
                        ScanHistoryRepository.getInstance(applicationContext).saveScan(pending)
                    }
                } else {
                    null
                }
                handler.post {
                    if (saveResult == null) {
                        pendingRetryScan = null
                        saveStatusMessage = null
                        saveStatusError = false
                    } else if (saveResult.isSuccess) {
                        pendingRetryScan = null
                        saveStatusMessage = "Saved to History"
                        saveStatusError = false
                    } else {
                        pendingRetryScan = pending
                        saveStatusMessage = "Could not save to History"
                        saveStatusError = true
                    }
                    lastAnalysis = analysis
                    lastAnalysisAt = System.currentTimeMillis()
                    if (panelView == null) return@post
                    setPanelMessage(
                        if (showWhy) whyText(analysis)
                        else "${analysis.detectedTitle}\nGrade ${analysis.grade} · ${analysis.score}/10\n" +
                            "${analysis.explanation}\n\nTap “Why this grade?” for the breakdown."
                    )
                    updateSaveStatusViews()
                }
            } else {
                val err = result.exceptionOrNull()
                handler.post {
                    clearSaveStatus()
                    if (panelView == null) return@post
                    setPanelMessage(
                        if (err is NoProductException) {
                            "No single product found on this screen. Open a product page and try again."
                        } else {
                            "Couldn't reach backend: ${err?.message}"
                        }
                    )
                }
            }
        }.start()
    }
        // ── Highlight the greenest product on screen ──────────────────

    private fun findBestOnScreen(lines: List<String>, boxes: IntArray) {
        handler.removeCallbacks(captureTimeout)
        captureBusy = false
        clearSaveStatus()
        panelMessage = "Comparing the products on this screen…"
        if (floatingView == null) addFloatingButton()
        removePanel()
        showPanel()

        val screenLines = lines.mapIndexedNotNull { i, text ->
            if (i * 4 + 3 >= boxes.size) null
            else ScreenLine(i, boxes[i * 4], boxes[i * 4 + 1], text)
        }
        Thread {
            val result = BestOnScreenClient.rank(screenLines)
            handler.post {
                if (panelView == null && floatingView == null) return@post
                result.fold(
                    onSuccess = { ranked -> showBestResult(ranked, boxes) },
                    onFailure = { e ->
                        setPanelMessage(
                            when (e) {
                                is NoProductException ->
                                    "I couldn't find a product list on this screen. Open a search-results page and try again."
                                is NotEnoughProductsException ->
                                    "Only one product is visible. Scroll so two or more show, then try again."
                                else -> "Couldn't reach backend: ${e.message}"
                            }
                        )
                    }
                )
            }
        }.start()
    }

    private fun showBestResult(ranked: List<RankedProduct>, boxes: IntArray) {
        val best = ranked.firstOrNull() ?: return
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = 0
        var bottom = 0
        for (id in best.lineIds) {
            if (id < 0 || id * 4 + 3 >= boxes.size) continue
            left = minOf(left, boxes[id * 4])
            top = minOf(top, boxes[id * 4 + 1])
            right = maxOf(right, boxes[id * 4 + 2])
            bottom = maxOf(bottom, boxes[id * 4 + 3])
        }
        val summary = "Greenest on this screen: ${best.title}\n" +
            "Grade ${best.grade} · ${best.score}/10 · compared ${ranked.size} products"
        if (left == Int.MAX_VALUE) {
            setPanelMessage("$summary\n(I couldn't work out where it is on the screen.)")
            return
        }
        panelMessage = summary
        removePanel()
        showHighlight(Rect(left, top, right, bottom), "Greenest pick · ${best.grade} ${best.score}")
    }

        private fun showHighlight(rect: Rect, label: String, autoHide: Boolean = true) {
        removeHighlight()
        val pad = dpToPx(8)
        val chipH = dpToPx(26)
        val screenW = resources.displayMetrics.widthPixels
        val left = (rect.left - pad).coerceAtLeast(0)
        val top = (rect.top - pad - chipH).coerceAtLeast(0)
        val width = (rect.right + pad - left).coerceAtMost(screenW - left)
        val height = rect.bottom + pad - top

        val box = FrameLayout(this)
        box.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(12).toFloat()
            setColor(AndroidColor.argb(40, 34, 197, 94))
            setStroke(dpToPx(3), AndroidColor.parseColor("#22C55E"))
        }
        val chip = TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(pureWhite)
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(dpToPx(10), dpToPx(4), dpToPx(10), dpToPx(4))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dpToPx(12).toFloat()
                setColor(AndroidColor.parseColor("#16A34A"))
            }
        }
        box.addView(
            chip,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dpToPx(8), dpToPx(6), 0, 0) }
        )

        val params = WindowManager.LayoutParams(
            width, height,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = left
            y = top
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        }
        highlightView = box
        windowManager.addView(box, params)
        handler.removeCallbacks(clearHighlight)
        if (autoHide) handler.postDelayed(clearHighlight, 12_000)
    }

    private fun removeHighlight() {
        handler.removeCallbacks(clearHighlight)
        highlightView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            highlightView = null
        }
    }
        // ── Scroll session UI ─────────────────────────────────────────

        private fun showBanner(count: Int) {
        val text = when {
            count == 0 -> "Scroll through the results (2–3 swipes), then tap Done"
            count >= 5 -> "$count screens read — tap Done"
            else -> "$count screen${if (count == 1) "" else "s"} read — keep scrolling, then tap Done"
        }
        showBannerRow(text, "Done") { finishScrolling() }
    }

    private fun showBannerRow(text: String, buttonLabel: String, onClick: () -> Unit) {
        val existing = bannerText
        if (existing != null) {
            existing.text = text
            bannerButton?.text = buttonLabel
            bannerButton?.setOnClickListener { onClick() }
            return
        }
        val row = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(16), dpToPx(8), dpToPx(12), dpToPx(8))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dpToPx(16).toFloat()
                setColor(deepTeal)
            }
        }
        val label = TextView(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(pureWhite)
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )
        }
        val button = TextView(this).apply {
            this.text = buttonLabel
            textSize = 14f
            setTextColor(deepTeal)
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(8))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dpToPx(14).toFloat()
                setColor(richMint)
            }
            setOnClickListener { onClick() }
        }
        row.addView(label)
        row.addView(button)
        val params = WindowManager.LayoutParams(
            resources.displayMetrics.widthPixels - dpToPx(24),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dpToPx(8)
        }
        bannerView = row
        bannerText = label
        bannerButton = button
        windowManager.addView(row, params)
    }

    private fun removeBanner() {
        bannerView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        bannerView = null
        bannerText = null
        bannerButton = null
    }

    private fun finishScrolling() {
        bannerText?.text = "Reading what you scrolled past…"
        startService(
            Intent(this, ScreenCaptureService::class.java)
                .setAction(ScreenCaptureService.ACTION_FINISH_SCROLL)
        )
    }

    private fun rankScrolled(screens: List<List<ScreenLine>>) {
        removeBanner()
        handler.removeCallbacks(captureTimeout)
        captureBusy = false
        clearSaveStatus()
        pendingScreens = screens
        panelMessage = "Comparing the products you scrolled past…"
        if (floatingView == null) addFloatingButton()
        removePanel()
        showPanel()
        Thread {
            val result = BestOnScreenClient.rankAcross(screens)
            handler.post {
                if (panelView == null && floatingView == null) return@post
                result.fold(
                    onSuccess = { ranked ->
                        pendingScreens = null
                        startTrackingBest(ranked)
                    },
                    onFailure = { e ->
                    stopCaptureSession()
                        if (e is NoProductException || e is NotEnoughProductsException) pendingScreens = null
                        setPanelMessage(
                            when (e) {
                                is NoProductException ->
                                    "I couldn't find a product list in what you scrolled. Open a search-results page and try again."
                                is NotEnoughProductsException ->
                                    "Only one product was found. Scroll through more results and try again."
                                else ->
                                    "Couldn't reach backend: ${e.message}\nTap Find greener alternatives to try the same screens again."
                            }
                        )
                    }
                )
            }
        }.start()
    }
        private fun startTrackingBest(ranked: List<RankedProduct>) {
        val best = ranked.firstOrNull() ?: return
        val top = ranked.take(3).mapIndexed { i, p ->
            "${i + 1}. ${p.title} (${p.grade} ${p.score})"
        }.joinToString("\n")
        panelMessage = "Greenest of ${ranked.size} products:\n$top"
        trackLabel = "Greenest pick · ${best.grade} ${best.score}"
        tracking = true
        captureBusy = true          // keeps the button watcher out while we track
        removePanel()
        removeFloatingButton()      // their text would be read as part of the screen
        showBannerRow("Greenest: ${best.title}\nScroll until you see it", "Stop") { endTracking() }
        startService(
            Intent(this, ScreenCaptureService::class.java)
                .setAction(ScreenCaptureService.ACTION_TRACK)
                .putExtra(ScreenCaptureService.EXTRA_SCREEN, best.screen)
                .putExtra(ScreenCaptureService.EXTRA_TITLE, best.title)
        )
        handler.removeCallbacks(trackTimeout)
        handler.postDelayed(trackTimeout, 65_000)
    }

    private fun endTracking(fromService: Boolean = false) {
        if (!tracking) return
        tracking = false
        handler.removeCallbacks(trackTimeout)
        if (!fromService) stopCaptureSession()
        removeBanner()
        removeHighlight()
        captureBusy = false
        if (floatingView == null) addFloatingButton()
        removePanel()
        showPanel()
    }

    private fun stopCaptureSession() {
        startService(
            Intent(this, ScreenCaptureService::class.java)
                .setAction(ScreenCaptureService.ACTION_STOP_TRACK)
        )
    }
        // ── "Why this grade?" ─────────────────────────────────────────

    /** Explains the product just analysed; if there isn't a recent one, analyses first. */
    private fun showWhyGrade() {
        val recent = lastAnalysis
        if (recent != null && System.currentTimeMillis() - lastAnalysisAt < 10 * 60 * 1000) {
            setPanelMessage(whyText(recent))
        } else {
            beginCapture(CaptureMode.WHY)
        }
    }

    private fun num(v: Double): String =
        if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

    private fun whyText(a: AnalysisResult): String {
        // Weights are the ones the backend uses to combine the four ratings
        val rated = listOf(
            Triple("Materials", a.materialsScore, 50),
            Triple("Lifespan & reuse", a.lifespanScore, 25),
            Triple("End of life", a.endOfLifeScore, 20),
            Triple("Evidence in listing", a.evidenceScore, 5)
        ).filter { it.second != null }
        if (rated.isEmpty()) {
            return "${a.detectedTitle}\nGrade ${a.grade} · ${num(a.score)}/10\n" +
                "The score breakdown isn't available for this scan. Analyse the product again."
        }
        val lines = rated.joinToString("\n") { (name, value, weight) ->
            "• $name: ${num(value!!)}/10 ($weight% of the score)"
        }
        val strongest = rated.maxByOrNull { it.second!! }!!.first
        val weakest = rated.minByOrNull { it.second!! }!!.first
        val materials = if (a.materials.isEmpty()) "not stated" else a.materials.joinToString(", ")
        val footprint = listOfNotNull(
            a.carbonKg?.let { "CO₂ ≈ ${num(it)} kg" },
            a.waterLiters?.let { "water ≈ ${num(it)} L" }
        ).joinToString(" · ")
        return buildString {
            append("Why grade ${a.grade} (${num(a.score)}/10)?\n${a.detectedTitle}\n\n$lines\n\n")
            append("Strongest: $strongest · Weakest: $weakest\nMaterials: $materials")
            if (footprint.isNotEmpty()) append("\nRough estimate per item: $footprint")
            if (a.confidence.isNotBlank()) append("\nConfidence: ${a.confidence}")
            append("\nEstimated from the listing text, not a certified rating.")
        }
    }


    private fun removePanel() {
        panelView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            panelView = null
        }
        isPanelVisible = false
        resultText = null
        saveStatusText = null
        retrySaveButton = null
    }

    // ─────────────────────────────────────────────────────────────────
    // Utility
    // ─────────────────────────────────────────────────────────────────

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
