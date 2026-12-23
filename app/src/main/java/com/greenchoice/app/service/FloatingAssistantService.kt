package com.greenchoice.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.os.IBinder
import android.transition.Fade
import android.transition.TransitionManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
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
    private lateinit var overlayFonts: OverlayFonts
    private var floatingView: View? = null
    private var panelView: View? = null
    private var panelRootCard: FrameLayout? = null
    private var panelHeaderHost: LinearLayout? = null
    private var panelBodyHost: MaxHeightScrollView? = null
    private var captureBusy = false
    private var panelMessage: String? = null
    private var captureRetailer: String? = null
    private var pendingRetryScan: PendingScanSave? = null
    private var saveSucceeded = false
    private var saveStatusError = false
    private var isSavingRetry = false
    private enum class PanelState {
        MENU, LOADING, ANALYSIS_RESULT, GRADE_BREAKDOWN, COMPARISON_RESULT, ERROR
    }
    private var panelState = PanelState.MENU
    private var breakdownReturnState = PanelState.MENU
    private var errorReturnState = PanelState.MENU
    private var errorRetryLabel: String? = null
    private var errorRetryAction: (() -> Unit)? = null
    private enum class CaptureMode { ANALYSE, BEST , SCROLL , WHY}
    private var captureMode = CaptureMode.ANALYSE
    private var highlightView: View? = null
    private var bannerView: View? = null
    private var bannerText: TextView? = null
    private var pendingScreens: List<List<ScreenLine>>? = null
    private var lastRankedProducts: List<RankedProduct> = emptyList()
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
        overlayFonts = OverlayFonts(this)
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
        val buttonSize = dpToPx(56)
        val params = WindowManager.LayoutParams(
            buttonSize,
            buttonSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = lastX ?: dpToPx(20)
            y = lastY ?: dpToPx(100)
        }

        // Build the circular Deep Emerald button with outlined vector leaf icon
        val button = buildCircleButton()

        // Drag + tap logic
        var initialX = 0; var initialY = 0
        var touchX = 0f; var touchY = 0f
        var isDragging = false

        button.setOnTouchListener { v, event ->
            val animEnabled = OverlayUiFactory.areAnimationsEnabled(this)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x; initialY = params.y
                    touchX = event.rawX; touchY = event.rawY
                    isDragging = false
                    if (animEnabled) {
                        v.animate().scaleX(0.92f).scaleY(0.92f).alpha(0.90f).setDuration(90).start()
                    }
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
                    if (animEnabled) {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120).start()
                    }
                    if (!isDragging) {
                        // Tap: toggle the main menu panel
                        removeHighlight()
                        if (isPanelVisible) {
                            removePanel()
                        } else {
                            panelState = PanelState.MENU
                            showPanel()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (animEnabled) {
                        v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120).start()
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
        return OverlayUiFactory.createFloatingButtonView(this)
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
        if (panelView != null) {
            renderPanelState(animateContent = true)
            return
        }
        isPanelVisible = true

        val metrics = resources.displayMetrics
        val panelWidth = minOf(dpToPx(324), metrics.widthPixels - dpToPx(24)).coerceAtLeast(dpToPx(240))
        val panelHeight = WindowManager.LayoutParams.WRAP_CONTENT
        val safeBottomMargin = dpToPx(164).coerceAtMost((metrics.heightPixels * 0.30f).toInt())

        val params = WindowManager.LayoutParams(
            panelWidth,
            panelHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = dpToPx(12)
            y = safeBottomMargin
        }

        val panel = buildPanel()
        panelView = panel
        windowManager.addView(panel, params)

        if (OverlayUiFactory.areAnimationsEnabled(this)) {
            panelRootCard?.apply {
                alpha = 0f
                scaleX = 0.95f
                scaleY = 0.95f
                pivotX = panelWidth.toFloat()
                pivotY = panelHeight.toFloat()
                animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(180L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
    }

    private fun buildPanel(): View {
        val ctx = this
        val metrics = resources.displayMetrics
        val maxBodyHeight = ((metrics.heightPixels * 0.62f).toInt() - dpToPx(64)).coerceAtLeast(dpToPx(180))

        val container = FrameLayout(ctx).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                setColor(OverlayColors.WHITE_BG)
                cornerRadius = dpToPx(22).toFloat()
                setStroke(maxOf(1, dpToPx(1)), OverlayColors.LIGHT_DIVIDER)
            }
            elevation = dpToPx(10).toFloat()
        }
        panelRootCard = container

        val rootLayout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }

        val headerHost = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        panelHeaderHost = headerHost
        rootLayout.addView(headerHost)

        val bodyHost = MaxHeightScrollView(ctx, maxBodyHeight).apply {
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        panelBodyHost = bodyHost
        rootLayout.addView(bodyHost)

        container.addView(
            rootLayout,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        renderPanelState(animateContent = false)
        return container
    }

    private fun renderPanelState(animateContent: Boolean) {
        val headerHost = panelHeaderHost ?: return
        val bodyHost = panelBodyHost ?: return
        val animEnabled = OverlayUiFactory.areAnimationsEnabled(this)

        if (animateContent && animEnabled) {
            panelRootCard?.let {
                TransitionManager.beginDelayedTransition(it, Fade().setDuration(160L))
            }
        }

        val showBack = panelState != PanelState.MENU && panelState != PanelState.LOADING
        headerHost.removeAllViews()
        headerHost.addView(
            OverlayUiFactory.createOverlayHeader(
                ctx = this,
                fonts = overlayFonts,
                showBack = showBack,
                onBack = { handleBackNavigation() },
                onClose = { removePanel() }
            )
        )

        bodyHost.removeAllViews()
        bodyHost.scrollTo(0, 0)

        val contentView: View = when (panelState) {
            PanelState.MENU -> {
                OverlayUiFactory.showMenuContent(
                    ctx = this,
                    fonts = overlayFonts,
                    animationsEnabled = animEnabled,
                    onAnalyse = { beginCapture() },
                    onWhyGrade = { showWhyGrade() },
                    onFindSustainable = { beginCapture(CaptureMode.SCROLL) }
                )
            }
            PanelState.LOADING -> {
                OverlayUiFactory.createLoadingView(
                    ctx = this,
                    fonts = overlayFonts,
                    message = panelMessage ?: "Working…"
                )
            }
            PanelState.ANALYSIS_RESULT -> {
                val analysis = lastAnalysis
                if (analysis == null) {
                    panelState = PanelState.MENU
                    OverlayUiFactory.showMenuContent(
                        ctx = this,
                        fonts = overlayFonts,
                        animationsEnabled = animEnabled,
                        onAnalyse = { beginCapture() },
                        onWhyGrade = { showWhyGrade() },
                        onFindSustainable = { beginCapture(CaptureMode.SCROLL) }
                    )
                } else {
                    OverlayUiFactory.showAnalysisContent(
                        ctx = this,
                        fonts = overlayFonts,
                        animationsEnabled = animEnabled,
                        analysis = analysis,
                        formatNum = ::num,
                        saveSucceeded = saveSucceeded,
                        saveError = saveStatusError,
                        isRetryingSave = isSavingRetry,
                        hasPendingRetrySave = pendingRetryScan != null,
                        onRetrySave = { retryPendingSave() },
                        onWhyThisGrade = {
                            breakdownReturnState = PanelState.ANALYSIS_RESULT
                            panelState = PanelState.GRADE_BREAKDOWN
                            renderPanelState(animateContent = true)
                        }
                    )
                }
            }
            PanelState.GRADE_BREAKDOWN -> {
                val analysis = lastAnalysis
                if (analysis == null) {
                    panelState = PanelState.MENU
                    OverlayUiFactory.showMenuContent(
                        ctx = this,
                        fonts = overlayFonts,
                        animationsEnabled = animEnabled,
                        onAnalyse = { beginCapture() },
                        onWhyGrade = { showWhyGrade() },
                        onFindSustainable = { beginCapture(CaptureMode.SCROLL) }
                    )
                } else {
                    OverlayUiFactory.showBreakdownContent(
                        ctx = this,
                        fonts = overlayFonts,
                        animationsEnabled = animEnabled,
                        analysis = analysis,
                        formatNum = ::num,
                        saveSucceeded = saveSucceeded,
                        saveError = saveStatusError,
                        isRetryingSave = isSavingRetry,
                        hasPendingRetrySave = pendingRetryScan != null,
                        onRetrySave = { retryPendingSave() }
                    )
                }
            }
            PanelState.COMPARISON_RESULT -> {
                OverlayUiFactory.showComparisonContent(
                    ctx = this,
                    fonts = overlayFonts,
                    ranked = lastRankedProducts,
                    formatNum = ::num
                )
            }
            PanelState.ERROR -> {
                OverlayUiFactory.createErrorView(
                    ctx = this,
                    fonts = overlayFonts,
                    animationsEnabled = animEnabled,
                    message = panelMessage ?: "Something went wrong.",
                    retryLabel = errorRetryLabel,
                    onRetry = errorRetryAction,
                    onBackToMenu = {
                        panelState = PanelState.MENU
                        renderPanelState(animateContent = true)
                    }
                )
            }
        }
        bodyHost.addView(contentView)
    }

    private fun handleBackNavigation() {
        panelState = when (panelState) {
            PanelState.GRADE_BREAKDOWN -> {
                if (breakdownReturnState == PanelState.ANALYSIS_RESULT && lastAnalysis != null) {
                    PanelState.ANALYSIS_RESULT
                } else {
                    PanelState.MENU
                }
            }
            PanelState.ERROR -> errorReturnState
            PanelState.ANALYSIS_RESULT,
            PanelState.COMPARISON_RESULT,
            PanelState.LOADING,
            PanelState.MENU -> PanelState.MENU
        }
        renderPanelState(animateContent = true)
    }
    private fun runTestAnalysis() {
        panelState = PanelState.LOADING
        panelMessage = "Analysing…"
        showPanel()
        Thread {
            val result = BackendClient.analyze(
                title = "Go24 pexpo Stainless Steel Water Bottle Fererro Knight Black 1000ml",
                description = "Leakproof lid, BPA Free, Hot & Cold, food-grade stainless steel."
            )
            handler.post {
                if (panelView == null) return@post
                result.fold(
                    onSuccess = { r ->
                        lastAnalysis = r
                        lastAnalysisAt = System.currentTimeMillis()
                        breakdownReturnState = PanelState.ANALYSIS_RESULT
                        panelState = PanelState.ANALYSIS_RESULT
                        renderPanelState(animateContent = true)
                    },
                    onFailure = { e ->
                        showError(
                            message = "Couldn't reach backend: ${e.message}",
                            returnState = PanelState.MENU
                        )
                    }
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
            showError(
                message = "The Amazon app blocks screen capture on this phone. Open Amazon.in in Chrome to compare products.",
                returnState = PanelState.MENU
            )
            return
        }
        if (mode == CaptureMode.WHY && lastForegroundPackage == "in.amazon.mShop.android.shopping") {
            showError(
                message = "The Amazon app blocks screen capture on this phone. Tap Share on the product page and choose GreenChoice.",
                returnState = PanelState.MENU
            )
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
        panelState = PanelState.LOADING
        panelMessage = "Waiting for screen-capture permission…"
        if (panelView != null) renderPanelState(animateContent = true)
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

    private fun showError(
        message: String,
        returnState: PanelState = PanelState.MENU,
        retryLabel: String? = null,
        retryAction: (() -> Unit)? = null
    ) {
        panelMessage = message
        errorReturnState = returnState
        errorRetryLabel = retryLabel
        errorRetryAction = retryAction
        panelState = PanelState.ERROR
        if (panelView != null) renderPanelState(animateContent = true)
    }

    /** Ends the capture flow, brings the button back and shows `message` in the panel. */
    private fun endCapture(message: String) {
        removeBanner()
        handler.removeCallbacks(captureTimeout)
        captureBusy = false
        clearSaveStatus()
        panelMessage = message
        errorReturnState = PanelState.MENU
        errorRetryLabel = null
        errorRetryAction = null
        panelState = PanelState.ERROR
        if (floatingView == null) addFloatingButton()
        removePanel()
        showPanel()
    }

    private fun clearSaveStatus() {
        pendingRetryScan = null
        saveSucceeded = false
        saveStatusError = false
        isSavingRetry = false
    }

    private fun retryPendingSave() {
        val pending = pendingRetryScan ?: return
        if (isSavingRetry) return
        isSavingRetry = true
        saveStatusError = false
        if (panelView != null) renderPanelState(animateContent = false)
        Thread {
            val saveResult = runBlocking {
                ScanHistoryRepository.getInstance(applicationContext).saveScan(pending)
            }
            handler.post {
                isSavingRetry = false
                if (saveResult.isSuccess) {
                    pendingRetryScan = null
                    saveSucceeded = true
                    saveStatusError = false
                } else {
                    pendingRetryScan = pending
                    saveSucceeded = false
                    saveStatusError = true
                }
                if (panelView != null &&
                    (panelState == PanelState.ANALYSIS_RESULT || panelState == PanelState.GRADE_BREAKDOWN)
                ) {
                    renderPanelState(animateContent = false)
                }
            }
        }.start()
    }

    private fun analyseCapturedText(text: String) {
        handler.removeCallbacks(captureTimeout)
        captureBusy = false
        clearSaveStatus()
        val retailerForScan = captureRetailer
        val showWhy = captureMode == CaptureMode.WHY
        panelState = PanelState.LOADING
        panelMessage = "Analysing your product…"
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
                        saveSucceeded = false
                        saveStatusError = false
                    } else if (saveResult.isSuccess) {
                        pendingRetryScan = null
                        saveSucceeded = true
                        saveStatusError = false
                    } else {
                        pendingRetryScan = pending
                        saveSucceeded = false
                        saveStatusError = true
                    }
                    lastAnalysis = analysis
                    lastAnalysisAt = System.currentTimeMillis()
                    breakdownReturnState = if (showWhy) PanelState.MENU else PanelState.ANALYSIS_RESULT
                    panelState = if (showWhy) PanelState.GRADE_BREAKDOWN else PanelState.ANALYSIS_RESULT
                    if (panelView != null) {
                        renderPanelState(animateContent = true)
                    }
                }
            } else {
                val err = result.exceptionOrNull()
                handler.post {
                    clearSaveStatus()
                    if (panelView == null) return@post
                    showError(
                        message = if (err is NoProductException) {
                            "No single product found on this screen. Open a product page and try again."
                        } else {
                            "Couldn't reach backend: ${err?.message}"
                        },
                        returnState = PanelState.MENU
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
        panelState = PanelState.LOADING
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
                        showError(
                            message = when (e) {
                                is NoProductException ->
                                    "I couldn't find a product list on this screen. Open a search-results page and try again."
                                is NotEnoughProductsException ->
                                    "Only one product is visible. Scroll so two or more show, then try again."
                                else -> "Couldn't reach backend: ${e.message}"
                            },
                            returnState = PanelState.MENU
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
        lastRankedProducts = ranked
        panelState = PanelState.COMPARISON_RESULT
        if (left == Int.MAX_VALUE) {
            if (panelView != null) renderPanelState(animateContent = true) else showPanel()
            return
        }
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
            setTextColor(OverlayColors.WHITE_BG)
            typeface = overlayFonts.semibold
            setPadding(dpToPx(10), dpToPx(4), dpToPx(10), dpToPx(4))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dpToPx(12).toFloat()
                setColor(OverlayColors.PRIMARY_EMERALD)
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
            setPadding(dpToPx(16), dpToPx(10), dpToPx(12), dpToPx(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dpToPx(16).toFloat()
                setColor(OverlayColors.DEEP_EMERALD)
            }
        }
        val label = TextView(this).apply {
            this.text = text
            textSize = 13f
            setTextColor(OverlayColors.WHITE_BG)
            typeface = overlayFonts.regular
            layoutParams = android.widget.LinearLayout.LayoutParams(
                0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )
        }
        val button = TextView(this).apply {
            this.text = buttonLabel
            textSize = 14f
            setTextColor(OverlayColors.DEEP_EMERALD)
            typeface = overlayFonts.semibold
            setPadding(dpToPx(16), dpToPx(8), dpToPx(16), dpToPx(8))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dpToPx(14).toFloat()
                setColor(OverlayColors.LIGHT_MINT)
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
        panelState = PanelState.LOADING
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
                        val isRetryable = !(e is NoProductException || e is NotEnoughProductsException)
                        if (!isRetryable) pendingScreens = null
                        showError(
                            message = when (e) {
                                is NoProductException ->
                                    "I couldn't find a product list in what you scrolled. Open a search-results page and try again."
                                is NotEnoughProductsException ->
                                    "Only one product was found. Scroll through more results and try again."
                                else ->
                                    "Couldn't reach backend: ${e.message}"
                            },
                            returnState = PanelState.MENU,
                            retryLabel = if (isRetryable && pendingScreens != null) "Try again" else null,
                            retryAction = if (isRetryable) {
                                { pendingScreens?.let { rankScrolled(it) } }
                            } else {
                                null
                            }
                        )
                    }
                )
            }
        }.start()
    }
        private fun startTrackingBest(ranked: List<RankedProduct>) {
        val best = ranked.firstOrNull() ?: return
        lastRankedProducts = ranked
        panelState = PanelState.COMPARISON_RESULT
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
        panelState = PanelState.COMPARISON_RESULT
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
            breakdownReturnState = PanelState.MENU
            panelState = PanelState.GRADE_BREAKDOWN
            if (panelView != null) renderPanelState(animateContent = true) else showPanel()
        } else {
            beginCapture(CaptureMode.WHY)
        }
    }

    private fun num(v: Double): String =
        if (v % 1.0 == 0.0) v.toInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

    private fun removePanel() {
        panelView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            panelView = null
        }
        isPanelVisible = false
        panelRootCard = null
        panelHeaderHost = null
        panelBodyHost = null
    }

    // ─────────────────────────────────────────────────────────────────
    // Utility
    // ─────────────────────────────────────────────────────────────────

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
