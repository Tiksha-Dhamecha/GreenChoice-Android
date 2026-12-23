package com.greenchoice.app.service

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.provider.Settings
import android.text.TextUtils
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import com.greenchoice.app.R
import com.greenchoice.app.network.AnalysisResult
import com.greenchoice.app.network.RankedProduct
import kotlin.math.abs

internal object OverlayColors {
    val PRIMARY_EMERALD = Color.parseColor("#006B54")
    val DEEP_EMERALD = Color.parseColor("#005746")
    val SECONDARY_GREEN = Color.parseColor("#0F8068")
    val LIGHT_MINT = Color.parseColor("#E7F7F1")
    val MINT_ACCENT = Color.parseColor("#D6F2E6")
    val WHITE_BG = Color.parseColor("#FFFFFF")
    val PRIMARY_TEXT = Color.parseColor("#17211F")
    val SECONDARY_TEXT = Color.parseColor("#52615E")
    val LIGHT_DIVIDER = Color.parseColor("#E5EBE9")
    val SCORE_CARD_DIVIDER = Color.parseColor("#C7DFD7")
    val PROGRESS_BG = Color.parseColor("#DCE6E3")
    val ESTIMATE_BG = Color.parseColor("#F1F6F4")
    val SUCCESS_GREEN = Color.parseColor("#15803D")
    val WARNING_AMBER = Color.parseColor("#B45309")
    val WARNING_BG = Color.parseColor("#FFFBEB")
    val WARNING_BORDER = Color.parseColor("#FDE68A")
    val ERROR_RED = Color.parseColor("#B91C1C")
    val RIPPLE_TINT = Color.parseColor("#1A006B54")

    fun gradeBadgeColor(grade: String): Int {
        val letter = grade.trim().uppercase().firstOrNull() ?: return SECONDARY_TEXT
        return when (letter) {
            'A' -> Color.parseColor("#14532D") // Dark Green
            'B' -> PRIMARY_EMERALD              // Emerald Green
            'C' -> Color.parseColor("#B45309") // Dark Amber
            'D' -> Color.parseColor("#C2410C") // Orange
            'E' -> Color.parseColor("#9A3412") // Deep Orange
            'F' -> ERROR_RED                    // Red
            else -> SECONDARY_TEXT
        }
    }
}

internal class OverlayFonts(context: Context) {
    val regular: Typeface
    val medium: Typeface
    val semibold: Typeface
    val bold: Typeface

    init {
        regular = loadInterWeight(context, 400) ?: Typeface.SANS_SERIF
        medium = loadInterWeight(context, 500) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        semibold = loadInterWeight(context, 600) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        bold = loadInterWeight(context, 700) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private fun loadInterWeight(context: Context, weight: Int): Typeface? {
        return try {
            Typeface.Builder(context.assets, "fonts/Inter.ttf")
                .setFontVariationSettings("'wght' $weight")
                .build()
        } catch (_: Exception) {
            null
        }
    }
}

internal class MaxHeightScrollView(
    context: Context,
    private val maxHeightPx: Int
) : ScrollView(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val cappedHeightSpec = MeasureSpec.makeMeasureSpec(maxHeightPx, MeasureSpec.AT_MOST)
        super.onMeasure(widthMeasureSpec, cappedHeightSpec)
    }
}

internal class ChipWrapLayout(
    context: Context,
    private val horizontalSpacingPx: Int,
    private val verticalSpacingPx: Int
) : ViewGroup(context) {

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxWidth = MeasureSpec.getSize(widthMeasureSpec)
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val availableWidth = if (widthMode == MeasureSpec.UNSPECIFIED) Int.MAX_VALUE else maxWidth

        var rowWidth = 0
        var rowHeight = 0
        var totalHeight = 0
        var maxUsedWidth = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            val cw = child.measuredWidth
            val ch = child.measuredHeight

            val neededWidth = if (rowWidth == 0) cw else rowWidth + horizontalSpacingPx + cw
            if (rowWidth > 0 && neededWidth > availableWidth) {
                maxUsedWidth = maxOf(maxUsedWidth, rowWidth)
                totalHeight += rowHeight + verticalSpacingPx
                rowWidth = cw
                rowHeight = ch
            } else {
                rowWidth = neededWidth
                rowHeight = maxOf(rowHeight, ch)
            }
        }
        if (rowWidth > 0) {
            maxUsedWidth = maxOf(maxUsedWidth, rowWidth)
            totalHeight += rowHeight
        }

        val resolvedWidth = if (widthMode == MeasureSpec.EXACTLY) maxWidth else maxUsedWidth
        setMeasuredDimension(resolvedWidth, totalHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxWidth = r - l
        var x = 0
        var y = 0
        var rowHeight = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            val cw = child.measuredWidth
            val ch = child.measuredHeight

            if (x > 0 && x + cw > maxWidth) {
                x = 0
                y += rowHeight + verticalSpacingPx
                rowHeight = 0
            }

            child.layout(x, y, x + cw, y + ch)
            x += cw + horizontalSpacingPx
            rowHeight = maxOf(rowHeight, ch)
        }
    }
}

internal object OverlayUiFactory {

    fun dp(ctx: Context, value: Int): Int =
        (value * ctx.resources.displayMetrics.density).toInt()

    fun areAnimationsEnabled(ctx: Context): Boolean {
        return try {
            Settings.Global.getFloat(
                ctx.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            ) > 0f
        } catch (_: Exception) {
            true
        }
    }

    fun applyTouchScaleFeedback(view: View, animationsEnabled: Boolean) {
        view.setOnTouchListener { v, event ->
            if (!animationsEnabled) return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.97f).scaleY(0.97f).alpha(0.92f).setDuration(90).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120).start()
                }
            }
            false
        }
    }

    private fun roundedRipple(
        fillColor: Int,
        cornerRadiusPx: Float,
        strokeWidthPx: Int = 0,
        strokeColor: Int = 0
    ): android.graphics.drawable.Drawable {
        val base = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fillColor)
            cornerRadius = cornerRadiusPx
            if (strokeWidthPx > 0) setStroke(strokeWidthPx, strokeColor)
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(Color.WHITE)
            cornerRadius = cornerRadiusPx
        }
        return RippleDrawable(ColorStateList.valueOf(OverlayColors.RIPPLE_TINT), base, mask)
    }

    private fun vectorIcon(ctx: Context, resId: Int, sizeDp: Int, tintColor: Int): ImageView {
        return ImageView(ctx).apply {
            setImageResource(resId)
            imageTintList = ColorStateList.valueOf(tintColor)
            scaleType = ImageView.ScaleType.FIT_CENTER
            val sizePx = dp(ctx, sizeDp)
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        }
    }

    private fun styledText(
        ctx: Context,
        text: String,
        sizeSp: Float,
        color: Int,
        typeface: Typeface
    ): TextView {
        return TextView(ctx).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(color)
            this.typeface = typeface
            includeFontPadding = false
        }
    }

    fun horizontalDivider(ctx: Context, topMarginDp: Int = 0, bottomMarginDp: Int = 0): View {
        return View(ctx).apply {
            setBackgroundColor(OverlayColors.LIGHT_DIVIDER)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                maxOf(1, dp(ctx, 1))
            ).apply {
                setMargins(0, dp(ctx, topMarginDp), 0, dp(ctx, bottomMarginDp))
            }
        }
    }

    // ── Floating circular button ─────────────────────────────────────

    fun createFloatingButtonView(ctx: Context): FrameLayout {
        val frame = FrameLayout(ctx)
        frame.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(OverlayColors.DEEP_EMERALD)
            setStroke(maxOf(1, dp(ctx, 1)), Color.argb(35, 0, 0, 0))
        }
        frame.elevation = dp(ctx, 6).toFloat()

        val iconSize = dp(ctx, 28)
        val icon = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_gc_leaf)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        frame.addView(
            icon,
            FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER)
        )
        return frame
    }

    // ── Header ───────────────────────────────────────────────────────

    fun createOverlayHeader(
        ctx: Context,
        fonts: OverlayFonts,
        showBack: Boolean,
        onBack: () -> Unit,
        onClose: () -> Unit
    ): LinearLayout {
        val wrapper = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 10), dp(ctx, 10))
        }

        if (showBack) {
            val backHitSize = dp(ctx, 36)
            val backBtn = FrameLayout(ctx).apply {
                background = roundedRipple(Color.TRANSPARENT, dp(ctx, 18).toFloat())
                contentDescription = "Back"
                layoutParams = LinearLayout.LayoutParams(backHitSize, backHitSize).apply {
                    marginEnd = dp(ctx, 4)
                }
                setOnClickListener { onBack() }
            }
            val backIcon = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_gc_back)
                imageTintList = ColorStateList.valueOf(OverlayColors.PRIMARY_TEXT)
            }
            backBtn.addView(backIcon, FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20), Gravity.CENTER))
            row.addView(backBtn)
        }

        val leafIcon = vectorIcon(ctx, R.drawable.ic_gc_leaf, 22, OverlayColors.PRIMARY_EMERALD).apply {
            (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(ctx, 8)
        }
        row.addView(leafIcon)

        val title = styledText(
            ctx = ctx,
            text = "GreenChoice",
            sizeSp = 17.5f,
            color = OverlayColors.PRIMARY_TEXT,
            typeface = fonts.bold
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        row.addView(title)

        val closeHitSize = dp(ctx, 36)
        val closeBtn = FrameLayout(ctx).apply {
            background = roundedRipple(Color.TRANSPARENT, dp(ctx, 18).toFloat())
            contentDescription = "Close"
            layoutParams = LinearLayout.LayoutParams(closeHitSize, closeHitSize)
            setOnClickListener { onClose() }
        }
        val closeIcon = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_gc_close)
            imageTintList = ColorStateList.valueOf(OverlayColors.SECONDARY_TEXT)
        }
        closeBtn.addView(closeIcon, FrameLayout.LayoutParams(dp(ctx, 18), dp(ctx, 18), Gravity.CENTER))
        row.addView(closeBtn)

        wrapper.addView(row)
        wrapper.addView(horizontalDivider(ctx))
        return wrapper
    }

    // ── Screen 1: Main Menu ──────────────────────────────────────────

    fun showMenuContent(
        ctx: Context,
        fonts: OverlayFonts,
        animationsEnabled: Boolean,
        onAnalyse: () -> Unit,
        onWhyGrade: () -> Unit,
        onFindSustainable: () -> Unit
    ): LinearLayout {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 16))
        }

        col.addView(
            createMenuActionRow(ctx, fonts, animationsEnabled, R.drawable.ic_gc_search, "Analyse this product", onAnalyse)
        )
        col.addView(
            createMenuActionRow(ctx, fonts, animationsEnabled, R.drawable.ic_gc_leaf, "Why this grade?", onWhyGrade)
        )
        col.addView(
            createMenuActionRow(
                ctx, fonts, animationsEnabled, R.drawable.ic_gc_recycle, "Find sustainable product", onFindSustainable,
                bottomMarginDp = 0
            )
        )
        return col
    }

    fun createMenuActionRow(
        ctx: Context,
        fonts: OverlayFonts,
        animationsEnabled: Boolean,
        iconRes: Int,
        label: String,
        onClick: () -> Unit,
        bottomMarginDp: Int = 10
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(ctx, 58)
            setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
            background = roundedRipple(
                fillColor = OverlayColors.WHITE_BG,
                cornerRadiusPx = dp(ctx, 15).toFloat(),
                strokeWidthPx = maxOf(1, dp(ctx, 1)),
                strokeColor = OverlayColors.LIGHT_DIVIDER
            )
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(ctx, bottomMarginDp)
            }
            setOnClickListener { onClick() }
        }
        applyTouchScaleFeedback(row, animationsEnabled)

        val iconBoxSize = dp(ctx, 38)
        val iconBox = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.LIGHT_MINT)
                cornerRadius = dp(ctx, 11).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(iconBoxSize, iconBoxSize).apply {
                marginEnd = dp(ctx, 12)
            }
        }
        val icon = ImageView(ctx).apply {
            setImageResource(iconRes)
            imageTintList = ColorStateList.valueOf(OverlayColors.PRIMARY_EMERALD)
        }
        iconBox.addView(icon, FrameLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20), Gravity.CENTER))
        row.addView(iconBox)

        val labelView = styledText(
            ctx = ctx,
            text = label,
            sizeSp = 14.5f,
            color = OverlayColors.PRIMARY_TEXT,
            typeface = fonts.medium
        ).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        row.addView(labelView)

        val chevron = vectorIcon(ctx, R.drawable.ic_gc_chevron_right, 16, OverlayColors.SECONDARY_TEXT)
        row.addView(chevron)
        return row
    }

    // ── Screen 2: Product Analysis Result ────────────────────────────

    fun showAnalysisContent(
        ctx: Context,
        fonts: OverlayFonts,
        animationsEnabled: Boolean,
        analysis: AnalysisResult,
        formatNum: (Double) -> String,
        saveSucceeded: Boolean,
        saveError: Boolean,
        isRetryingSave: Boolean,
        hasPendingRetrySave: Boolean,
        onRetrySave: () -> Unit,
        onWhyThisGrade: () -> Unit
    ): LinearLayout {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 16))
        }

        // Product Title (wrapping, never truncated prematurely)
        val title = analysis.detectedTitle.ifBlank { "Analysed Product" }
        col.addView(
            styledText(ctx, title, 15.5f, OverlayColors.PRIMARY_TEXT, fonts.semibold).apply {
                setLineSpacing(dp(ctx, 2).toFloat(), 1.15f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(ctx, 12) }
            }
        )

        // Sustainability Score Card
        col.addView(
            createScoreCard(ctx, fonts, analysis.grade, formatNum(analysis.score)).apply {
                (layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(ctx, 12)
            }
        )

        // Material chips
        val cleanMaterials = analysis.materials.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanMaterials.isNotEmpty()) {
            val wrap = ChipWrapLayout(ctx, dp(ctx, 6), dp(ctx, 6)).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(ctx, 12) }
            }
            cleanMaterials.forEach { mat ->
                wrap.addView(createMaterialChip(ctx, fonts, mat))
            }
            col.addView(wrap)
        }

        // Explanation with local Read more / Show less toggle when long
        val explanationText = analysis.explanation.trim()
        if (explanationText.isNotEmpty()) {
            val isLong = explanationText.length > 220
            var expanded = !isLong
            val bodyView = styledText(
                ctx, explanationText, 14f, OverlayColors.PRIMARY_TEXT, fonts.regular
            ).apply {
                setLineSpacing(dp(ctx, 3).toFloat(), 1.25f)
                if (!expanded) {
                    maxLines = 4
                    ellipsize = TextUtils.TruncateAt.END
                }
            }
            col.addView(bodyView)

            if (isLong) {
                val toggleView = styledText(
                    ctx, "Read more", 13f, OverlayColors.PRIMARY_EMERALD, fonts.semibold
                ).apply {
                    setPadding(0, dp(ctx, 6), dp(ctx, 8), dp(ctx, 2))
                    setOnClickListener { tv ->
                        expanded = !expanded
                        if (animationsEnabled) {
                            TransitionManager.beginDelayedTransition(col, AutoTransition().setDuration(170))
                        }
                        if (expanded) {
                            bodyView.maxLines = Int.MAX_VALUE
                            bodyView.ellipsize = null
                            (tv as TextView).text = "Show less"
                        } else {
                            bodyView.maxLines = 4
                            bodyView.ellipsize = TextUtils.TruncateAt.END
                            (tv as TextView).text = "Read more"
                        }
                    }
                }
                col.addView(toggleView)
            }
        }

        col.addView(horizontalDivider(ctx, topMarginDp = 14, bottomMarginDp = 12))

        // Bottom Confirmation + "Why this grade?" button
        col.addView(
            createHistoryConfirmationRow(
                ctx = ctx,
                fonts = fonts,
                animationsEnabled = animationsEnabled,
                saveSucceeded = saveSucceeded,
                saveError = saveError,
                isRetryingSave = isRetryingSave,
                hasPendingRetrySave = hasPendingRetrySave,
                onRetrySave = onRetrySave,
                onWhyThisGrade = onWhyThisGrade
            )
        )

        return col
    }

    fun createScoreCard(
        ctx: Context,
        fonts: OverlayFonts,
        grade: String,
        formattedScore: String
    ): LinearLayout {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 14), dp(ctx, 14), dp(ctx, 14), dp(ctx, 14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.LIGHT_MINT)
                cornerRadius = dp(ctx, 16).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val badge = createGradeBadge(ctx, fonts, grade, sizeDp = 54, cornerDp = 14, textSp = 26f)
        card.addView(badge)

        val vDivider = View(ctx).apply {
            setBackgroundColor(OverlayColors.SCORE_CARD_DIVIDER)
            layoutParams = LinearLayout.LayoutParams(maxOf(1, dp(ctx, 1)), dp(ctx, 38)).apply {
                marginStart = dp(ctx, 14)
                marginEnd = dp(ctx, 14)
            }
        }
        card.addView(vDivider)

        val scoreCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        scoreCol.addView(
            styledText(ctx, "$formattedScore/10", 27f, OverlayColors.PRIMARY_TEXT, fonts.bold)
        )
        scoreCol.addView(
            styledText(ctx, "Sustainability score", 12.5f, OverlayColors.SECONDARY_TEXT, fonts.regular).apply {
                setPadding(0, dp(ctx, 2), 0, 0)
            }
        )
        card.addView(scoreCol)
        return card
    }

    fun createGradeBadge(
        ctx: Context,
        fonts: OverlayFonts,
        grade: String,
        sizeDp: Int,
        cornerDp: Int,
        textSp: Float
    ): FrameLayout {
        val sizePx = dp(ctx, sizeDp)
        val badge = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.gradeBadgeColor(grade))
                cornerRadius = dp(ctx, cornerDp).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        }
        val letter = styledText(
            ctx,
            grade.trim().uppercase().ifEmpty { "?" },
            textSp,
            Color.WHITE,
            fonts.bold
        ).apply {
            gravity = Gravity.CENTER
        }
        badge.addView(
            letter,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )
        return badge
    }

    fun createMaterialChip(ctx: Context, fonts: OverlayFonts, material: String): TextView {
        return styledText(ctx, material, 12.5f, OverlayColors.DEEP_EMERALD, fonts.medium).apply {
            setPadding(dp(ctx, 11), dp(ctx, 5), dp(ctx, 11), dp(ctx, 5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.LIGHT_MINT)
                cornerRadius = dp(ctx, 50).toFloat()
                setStroke(maxOf(1, dp(ctx, 1)), OverlayColors.MINT_ACCENT)
            }
        }
    }

    fun createHistoryConfirmationRow(
        ctx: Context,
        fonts: OverlayFonts,
        animationsEnabled: Boolean,
        saveSucceeded: Boolean,
        saveError: Boolean,
        isRetryingSave: Boolean,
        hasPendingRetrySave: Boolean,
        onRetrySave: () -> Unit,
        onWhyThisGrade: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Left: Saved confirmation OR Retry save state
        val statusContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(ctx, 8)
            }
        }

        when {
            isRetryingSave -> {
                statusContainer.addView(
                    styledText(ctx, "Saving…", 12.5f, OverlayColors.SECONDARY_TEXT, fonts.medium)
                )
            }
            saveSucceeded -> {
                val circleSize = dp(ctx, 20)
                val checkCircle = FrameLayout(ctx).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(OverlayColors.MINT_ACCENT)
                    }
                    layoutParams = LinearLayout.LayoutParams(circleSize, circleSize).apply {
                        marginEnd = dp(ctx, 6)
                    }
                }
                val check = ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_gc_check)
                    imageTintList = ColorStateList.valueOf(OverlayColors.SUCCESS_GREEN)
                }
                checkCircle.addView(check, FrameLayout.LayoutParams(dp(ctx, 12), dp(ctx, 12), Gravity.CENTER))
                statusContainer.addView(checkCircle)
                statusContainer.addView(
                    styledText(ctx, "Saved to History", 12.5f, OverlayColors.SECONDARY_TEXT, fonts.medium)
                )
            }
            saveError && hasPendingRetrySave -> {
                val retryBtn = styledText(
                    ctx, "Retry save", 12.5f, OverlayColors.WARNING_AMBER, fonts.semibold
                ).apply {
                    setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
                    background = roundedRipple(
                        fillColor = OverlayColors.WARNING_BG,
                        cornerRadiusPx = dp(ctx, 10).toFloat(),
                        strokeWidthPx = maxOf(1, dp(ctx, 1)),
                        strokeColor = OverlayColors.WARNING_BORDER
                    )
                    setOnClickListener { onRetrySave() }
                }
                applyTouchScaleFeedback(retryBtn, animationsEnabled)
                statusContainer.addView(retryBtn)
            }
        }
        row.addView(statusContainer)

        // Right: Emerald CTA button "Why this grade?"
        val whyButton = styledText(ctx, "Why this grade?", 13.5f, Color.WHITE, fonts.semibold).apply {
            setPadding(dp(ctx, 14), dp(ctx, 9), dp(ctx, 14), dp(ctx, 9))
            background = roundedRipple(OverlayColors.PRIMARY_EMERALD, dp(ctx, 12).toFloat())
            isClickable = true
            isFocusable = true
            setOnClickListener { onWhyThisGrade() }
        }
        applyTouchScaleFeedback(whyButton, animationsEnabled)
        row.addView(whyButton)

        return row
    }

    // ── Screen 3: Why This Grade ─────────────────────────────────────

    fun showBreakdownContent(
        ctx: Context,
        fonts: OverlayFonts,
        animationsEnabled: Boolean,
        analysis: AnalysisResult,
        formatNum: (Double) -> String,
        saveSucceeded: Boolean,
        saveError: Boolean,
        isRetryingSave: Boolean,
        hasPendingRetrySave: Boolean,
        onRetrySave: () -> Unit
    ): LinearLayout {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 16))
        }

        // Heading row: "Why grade B?" + Mint score pill
        val headingRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 14) }
        }

        headingRow.addView(
            styledText(
                ctx,
                "Why grade ${analysis.grade.trim()}?",
                16.5f,
                OverlayColors.PRIMARY_TEXT,
                fonts.semibold
            ).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(ctx, 8)
                }
            }
        )

        val scorePill = styledText(
            ctx,
            "${formatNum(analysis.score)}/10",
            13.5f,
            OverlayColors.DEEP_EMERALD,
            fonts.bold
        ).apply {
            setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.MINT_ACCENT)
                cornerRadius = dp(ctx, 10).toFloat()
            }
        }
        headingRow.addView(scorePill)
        col.addView(headingRow)

        val rated = listOf(
            Triple("Materials", analysis.materialsScore, 50),
            Triple("Lifespan & reuse", analysis.lifespanScore, 25),
            Triple("End of life", analysis.endOfLifeScore, 20),
            Triple("Evidence in listing", analysis.evidenceScore, 5)
        ).filter { it.second != null }

        if (rated.isEmpty()) {
            val emptyBox = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(OverlayColors.ESTIMATE_BG)
                    cornerRadius = dp(ctx, 12).toFloat()
                }
            }
            emptyBox.addView(
                styledText(
                    ctx,
                    "The score breakdown isn't available for this scan. Analyse the product again.",
                    13.5f,
                    OverlayColors.SECONDARY_TEXT,
                    fonts.regular
                )
            )
            col.addView(emptyBox)
            return col
        }

        // Factor progress bars
        rated.forEach { (label, scoreVal, weight) ->
            col.addView(
                createFactorProgressBar(
                    ctx = ctx,
                    fonts = fonts,
                    label = label,
                    weightPercent = weight,
                    score = scoreVal!!,
                    formatNum = formatNum,
                    animate = animationsEnabled
                )
            )
        }

        // Divider + Environmental estimates card
        if (analysis.carbonKg != null || analysis.waterLiters != null) {
            col.addView(horizontalDivider(ctx, topMarginDp = 4, bottomMarginDp = 12))
            col.addView(
                createEnvironmentalEstimateCard(
                    ctx = ctx,
                    fonts = fonts,
                    carbonKg = analysis.carbonKg,
                    waterLiters = analysis.waterLiters,
                    formatNum = formatNum
                )
            )
        }

        // Expandable "Additional details" preserving strongest, weakest, materials, confidence, disclaimer
        val strongest = rated.maxByOrNull { it.second!! }!!.first
        val weakest = rated.minByOrNull { it.second!! }!!.first
        val materialsStr = if (analysis.materials.isEmpty()) "not stated" else analysis.materials.joinToString(", ")

        var detailsExpanded = false
        val detailsContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.ESTIMATE_BG)
                cornerRadius = dp(ctx, 12).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(ctx, 8) }
        }
        if (analysis.detectedTitle.isNotBlank()) {
            detailsContainer.addView(detailLine(ctx, fonts, "Product: ${analysis.detectedTitle}", bottomDp = 4))
        }
        detailsContainer.addView(detailLine(ctx, fonts, "Strongest: $strongest · Weakest: $weakest", bottomDp = 4))
        detailsContainer.addView(detailLine(ctx, fonts, "Materials: $materialsStr", bottomDp = 4))
        if (analysis.confidence.isNotBlank()) {
            detailsContainer.addView(detailLine(ctx, fonts, "Confidence: ${analysis.confidence}", bottomDp = 4))
        }
        detailsContainer.addView(
            styledText(
                ctx,
                "Estimated from the listing text, not a certified rating.",
                12f,
                OverlayColors.SECONDARY_TEXT,
                fonts.regular
            )
        )

        val detailsToggle = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 10), 0, dp(ctx, 2))
            setOnClickListener {
                detailsExpanded = !detailsExpanded
                if (animationsEnabled) {
                    TransitionManager.beginDelayedTransition(col, AutoTransition().setDuration(180))
                }
                detailsContainer.visibility = if (detailsExpanded) View.VISIBLE else View.GONE
                val arrow = getChildAt(1) as ImageView
                arrow.animate().rotation(if (detailsExpanded) 90f else 0f).setDuration(160).start()
            }
        }
        detailsToggle.addView(
            styledText(ctx, "Additional details", 13f, OverlayColors.PRIMARY_EMERALD, fonts.medium).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        detailsToggle.addView(
            vectorIcon(ctx, R.drawable.ic_gc_chevron_right, 15, OverlayColors.PRIMARY_EMERALD)
        )
        col.addView(detailsToggle)
        col.addView(detailsContainer)

        // Optional save retry / confirmation footer if saving failed or succeeded
        if (saveSucceeded || (saveError && hasPendingRetrySave) || isRetryingSave) {
            col.addView(horizontalDivider(ctx, topMarginDp = 10, bottomMarginDp = 8))
            val footer = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            when {
                isRetryingSave -> footer.addView(
                    styledText(ctx, "Saving…", 12.5f, OverlayColors.SECONDARY_TEXT, fonts.medium)
                )
                saveSucceeded -> {
                    val circle = FrameLayout(ctx).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(OverlayColors.MINT_ACCENT)
                        }
                        layoutParams = LinearLayout.LayoutParams(dp(ctx, 18), dp(ctx, 18)).apply {
                            marginEnd = dp(ctx, 6)
                        }
                    }
                    circle.addView(
                        ImageView(ctx).apply {
                            setImageResource(R.drawable.ic_gc_check)
                            imageTintList = ColorStateList.valueOf(OverlayColors.SUCCESS_GREEN)
                        },
                        FrameLayout.LayoutParams(dp(ctx, 11), dp(ctx, 11), Gravity.CENTER)
                    )
                    footer.addView(circle)
                    footer.addView(
                        styledText(ctx, "Saved to History", 12.5f, OverlayColors.SECONDARY_TEXT, fonts.medium)
                    )
                }
                saveError && hasPendingRetrySave -> {
                    val retryChip = styledText(
                        ctx, "Could not save · Retry save", 12.5f, OverlayColors.WARNING_AMBER, fonts.semibold
                    ).apply {
                        setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6))
                        background = roundedRipple(
                            OverlayColors.WARNING_BG,
                            dp(ctx, 10).toFloat(),
                            maxOf(1, dp(ctx, 1)),
                            OverlayColors.WARNING_BORDER
                        )
                        setOnClickListener { onRetrySave() }
                    }
                    footer.addView(retryChip)
                }
            }
            col.addView(footer)
        }

        return col
    }

    private fun detailLine(ctx: Context, fonts: OverlayFonts, text: String, bottomDp: Int = 2): TextView {
        return styledText(ctx, text, 12.5f, OverlayColors.PRIMARY_TEXT, fonts.regular).apply {
            setLineSpacing(dp(ctx, 2).toFloat(), 1.15f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, bottomDp) }
        }
    }

    fun createFactorProgressBar(
        ctx: Context,
        fonts: OverlayFonts,
        label: String,
        weightPercent: Int,
        score: Double,
        formatNum: (Double) -> String,
        animate: Boolean
    ): LinearLayout {
        val block = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 12) }
        }

        val labelRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 6) }
        }

        val leftContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        leftContainer.addView(styledText(ctx, label, 13.5f, OverlayColors.PRIMARY_TEXT, fonts.medium))
        leftContainer.addView(styledText(ctx, " · $weightPercent%", 12f, OverlayColors.SECONDARY_TEXT, fonts.regular))
        labelRow.addView(leftContainer)

        labelRow.addView(
            styledText(ctx, "${formatNum(score)}/10", 13.5f, OverlayColors.PRIMARY_TEXT, fonts.semibold)
        )
        block.addView(labelRow)

        val barHeight = dp(ctx, 7)
        val barCorner = dp(ctx, 4).toFloat()
        val track = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.PROGRESS_BG)
                cornerRadius = barCorner
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                barHeight
            )
        }

        val fraction = (score / 10.0).coerceIn(0.0, 1.0).toFloat()
        val fill = View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.PRIMARY_EMERALD)
                cornerRadius = barCorner
            }
            layoutParams = FrameLayout.LayoutParams(0, barHeight)
        }
        track.addView(fill)

        track.post {
            val totalWidth = track.width
            if (totalWidth <= 0) return@post
            val targetWidth = (totalWidth * fraction).toInt().coerceIn(0, totalWidth)
            if (animate) {
                ValueAnimator.ofInt(0, targetWidth).apply {
                    duration = 190L
                    interpolator = DecelerateInterpolator()
                    addUpdateListener { anim ->
                        val lp = fill.layoutParams
                        lp.width = anim.animatedValue as Int
                        fill.layoutParams = lp
                    }
                    start()
                }
            } else {
                val lp = fill.layoutParams
                lp.width = targetWidth
                fill.layoutParams = lp
            }
        }

        block.addView(track)
        return block
    }

    fun createEnvironmentalEstimateCard(
        ctx: Context,
        fonts: OverlayFonts,
        carbonKg: Double?,
        waterLiters: Double?,
        formatNum: (Double) -> String
    ): LinearLayout {
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.ESTIMATE_BG)
                cornerRadius = dp(ctx, 14).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        card.addView(
            styledText(ctx, "Estimates per item", 13f, OverlayColors.PRIMARY_TEXT, fonts.semibold).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(ctx, 8) }
            }
        )

        val metricsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        if (carbonKg != null) {
            val co2Cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            co2Cell.addView(
                vectorIcon(ctx, R.drawable.ic_gc_co2_cloud, 18, OverlayColors.PRIMARY_EMERALD).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(ctx, 6)
                }
            )
            co2Cell.addView(
                styledText(ctx, "CO₂ ≈ ${formatNum(carbonKg)} kg", 13f, OverlayColors.PRIMARY_TEXT, fonts.semibold)
            )
            metricsRow.addView(co2Cell)
        }

        if (carbonKg != null && waterLiters != null) {
            metricsRow.addView(
                View(ctx).apply {
                    setBackgroundColor(OverlayColors.PROGRESS_BG)
                    layoutParams = LinearLayout.LayoutParams(maxOf(1, dp(ctx, 1)), dp(ctx, 20)).apply {
                        marginStart = dp(ctx, 8)
                        marginEnd = dp(ctx, 10)
                    }
                }
            )
        }

        if (waterLiters != null) {
            val waterCell = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            waterCell.addView(
                vectorIcon(ctx, R.drawable.ic_gc_water_drop, 18, OverlayColors.PRIMARY_EMERALD).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(ctx, 6)
                }
            )
            waterCell.addView(
                styledText(ctx, "Water ≈ ${formatNum(waterLiters)} L", 13f, OverlayColors.PRIMARY_TEXT, fonts.semibold)
            )
            metricsRow.addView(waterCell)
        }

        card.addView(metricsRow)
        return card
    }

    // ── Screen 4: Find Sustainable Product (Comparison) ──────────────

    fun showComparisonContent(
        ctx: Context,
        fonts: OverlayFonts,
        ranked: List<RankedProduct>,
        formatNum: (Double) -> String
    ): LinearLayout {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 14))
        }

        val count = ranked.size
        col.addView(
            styledText(
                ctx,
                "$count product${if (count == 1) "" else "s"} compared",
                16.5f,
                OverlayColors.PRIMARY_TEXT,
                fonts.semibold
            )
        )

        if (ranked.isNotEmpty()) {
            val topScore = ranked.maxOf { it.score }
            val tiedCount = ranked.count { abs(it.score - topScore) < 0.01 }
            val subtext = if (tiedCount > 1) {
                "$tiedCount tied for highest score"
            } else {
                "Highest score: ${formatNum(topScore)}/10"
            }
            col.addView(
                styledText(ctx, subtext, 13f, OverlayColors.SECONDARY_TEXT, fonts.regular).apply {
                    setPadding(0, dp(ctx, 3), 0, dp(ctx, 12))
                }
            )
        }

        ranked.forEachIndexed { index, product ->
            if (index > 0) {
                col.addView(horizontalDivider(ctx, topMarginDp = 4, bottomMarginDp = 4))
            }
            col.addView(createComparisonProductRow(ctx, fonts, index + 1, product, formatNum))
        }

        return col
    }

    fun createComparisonProductRow(
        ctx: Context,
        fonts: OverlayFonts,
        rank: Int,
        product: RankedProduct,
        formatNum: (Double) -> String
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(ctx, 8), 0, dp(ctx, 8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        // Left: Clean numbered light-mint square (no fake thumbnails)
        val rankSize = dp(ctx, 36)
        val rankBox = FrameLayout(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.LIGHT_MINT)
                cornerRadius = dp(ctx, 10).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(rankSize, rankSize).apply {
                marginEnd = dp(ctx, 10)
            }
        }
        rankBox.addView(
            styledText(ctx, rank.toString(), 14f, OverlayColors.DEEP_EMERALD, fonts.bold).apply {
                gravity = Gravity.CENTER
            },
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )
        row.addView(rankBox)

        // Center: Title + optional price
        val infoCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(ctx, 8)
            }
        }
        infoCol.addView(
            styledText(ctx, product.title.ifBlank { "Product $rank" }, 14f, OverlayColors.PRIMARY_TEXT, fonts.medium).apply {
                setLineSpacing(dp(ctx, 1).toFloat(), 1.12f)
            }
        )
        if (product.price.isNotBlank()) {
            infoCol.addView(
                styledText(ctx, product.price.trim(), 12f, OverlayColors.SECONDARY_TEXT, fonts.regular).apply {
                    setPadding(0, dp(ctx, 2), 0, 0)
                }
            )
        }
        row.addView(infoCol)

        // Right: Compact grade badge + numerical score
        val scoreGroup = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        scoreGroup.addView(
            createGradeBadge(ctx, fonts, product.grade, sizeDp = 26, cornerDp = 7, textSp = 13f).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(ctx, 8)
            }
        )
        scoreGroup.addView(
            styledText(ctx, "${formatNum(product.score)}/10", 13.5f, OverlayColors.PRIMARY_TEXT, fonts.semibold)
        )
        row.addView(scoreGroup)

        return row
    }

    // ── Loading State ────────────────────────────────────────────────

    fun createLoadingView(ctx: Context, fonts: OverlayFonts, message: String): LinearLayout {
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(ctx, 20), dp(ctx, 26), dp(ctx, 20), dp(ctx, 26))

            val spinnerSize = dp(ctx, 32)
            val spinner = ProgressBar(ctx).apply {
                isIndeterminate = true
                indeterminateTintList = ColorStateList.valueOf(OverlayColors.PRIMARY_EMERALD)
                layoutParams = LinearLayout.LayoutParams(spinnerSize, spinnerSize).apply {
                    bottomMargin = dp(ctx, 12)
                }
            }
            addView(spinner)

            addView(
                styledText(ctx, message, 14f, OverlayColors.PRIMARY_TEXT, fonts.medium).apply {
                    gravity = Gravity.CENTER
                    setLineSpacing(dp(ctx, 2).toFloat(), 1.2f)
                }
            )
        }
    }

    // ── Error State ──────────────────────────────────────────────────

    fun createErrorView(
        ctx: Context,
        fonts: OverlayFonts,
        animationsEnabled: Boolean,
        message: String,
        retryLabel: String?,
        onRetry: (() -> Unit)?,
        onBackToMenu: () -> Unit
    ): LinearLayout {
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 16), dp(ctx, 14), dp(ctx, 16), dp(ctx, 16))
        }

        val banner = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(OverlayColors.WARNING_BG)
                cornerRadius = dp(ctx, 14).toFloat()
                setStroke(maxOf(1, dp(ctx, 1)), OverlayColors.WARNING_BORDER)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(ctx, 12) }
        }

        banner.addView(
            vectorIcon(ctx, R.drawable.ic_gc_warning, 20, OverlayColors.WARNING_AMBER).apply {
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(ctx, 10)
            }
        )
        banner.addView(
            styledText(ctx, message, 13.5f, OverlayColors.PRIMARY_TEXT, fonts.regular).apply {
                setLineSpacing(dp(ctx, 2).toFloat(), 1.2f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        col.addView(banner)

        val actionsRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }

        val menuBtn = styledText(ctx, "Back to menu", 13.5f, OverlayColors.PRIMARY_EMERALD, fonts.medium).apply {
            setPadding(dp(ctx, 14), dp(ctx, 9), dp(ctx, 14), dp(ctx, 9))
            background = roundedRipple(
                OverlayColors.WHITE_BG,
                dp(ctx, 12).toFloat(),
                maxOf(1, dp(ctx, 1)),
                OverlayColors.LIGHT_DIVIDER
            )
            setOnClickListener { onBackToMenu() }
        }
        applyTouchScaleFeedback(menuBtn, animationsEnabled)
        actionsRow.addView(menuBtn)

        if (retryLabel != null && onRetry != null) {
            val retryBtn = styledText(ctx, retryLabel, 13.5f, Color.WHITE, fonts.semibold).apply {
                setPadding(dp(ctx, 14), dp(ctx, 9), dp(ctx, 14), dp(ctx, 9))
                background = roundedRipple(OverlayColors.PRIMARY_EMERALD, dp(ctx, 12).toFloat())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(ctx, 8) }
                setOnClickListener { onRetry() }
            }
            applyTouchScaleFeedback(retryBtn, animationsEnabled)
            actionsRow.addView(retryBtn)
        }

        col.addView(actionsRow)
        return col
    }
}
