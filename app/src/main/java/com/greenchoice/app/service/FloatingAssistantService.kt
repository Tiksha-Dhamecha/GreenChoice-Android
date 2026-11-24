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
        val SHOPPING_PACKAGES = setOf(
            "in.amazon.mShop.android.shopping",
            "com.flipkart.android",
            "com.myntra.android",
            "com.meesho.supply"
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
    private var isPanelVisible = false
    private val handler = Handler(Looper.getMainLooper())
    private var lastForegroundPackage: String? = null
    private var lastQueryTime = 0L
    private var lastX: Int? = null
    private var lastY: Int? = null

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
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(visibilityWatcher)
        removeFloatingButton()
        removeFloatingButton()
        removePanel()
        ServiceStateManager.setRunning(this, false)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ─────────────────────────────────────────────────────────────────
    // Floating button
    // ─────────────────────────────────────────────────────────────────
    private fun updateButtonVisibility() {
        // Without Usage access we can't tell which app is open, so keep the old behaviour
        val shouldShow = if (hasUsageAccess(this)) {
            val pkg = readForegroundPackage()
            pkg != null && pkg in SHOPPING_PACKAGES
        } else {
            true
        }

        if (shouldShow && floatingView == null) {
            addFloatingButton()
        } else if (!shouldShow && floatingView != null) {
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
        val disclaimer = TextView(ctx).apply {
            text = "⚠\uFE0F Requires testing on physical device"
            textSize = 10f
            setTextColor(secondaryText)
            setPadding(0, 0, 0, dpToPx(8))
        }
        inner.addView(disclaimer)

        // Action buttons
        listOf(
            "\uD83D\uDD0D  Analyse this product",        // 🔍
            "\uD83C\uDF3F  How sustainable is this?",   // 🌿
            "♻\uFE0F  Find greener alternatives"
        ).forEach { label ->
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
                    // AI backend not yet integrated — UI placeholder only
                }
            }
            val lp = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dpToPx(8)) }
            btn.layoutParams = lp
            inner.addView(btn)
        }

        // Note at bottom
        val note = TextView(ctx).apply {
            text = "AI analysis requires screen capture (not yet active)"
            textSize = 10f
            setTextColor(secondaryText)
            setPadding(0, dpToPx(4), 0, 0)
        }
        inner.addView(note)

        container.addView(
            inner,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        return container
    }

    private fun removePanel() {
        panelView?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
            panelView = null
        }
        isPanelVisible = false
    }

    // ─────────────────────────────────────────────────────────────────
    // Utility
    // ─────────────────────────────────────────────────────────────────

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}
