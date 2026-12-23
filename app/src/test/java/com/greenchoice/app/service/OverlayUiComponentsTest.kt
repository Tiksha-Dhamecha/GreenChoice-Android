package com.greenchoice.app.service

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.greenchoice.app.network.AnalysisResult
import com.greenchoice.app.network.RankedProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OverlayUiComponentsTest {

    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val fonts = OverlayFonts(ctx)
    private fun num(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v)

    private fun collectTexts(view: View): List<String> {
        val out = mutableListOf<String>()
        if (view is TextView && view.visibility == View.VISIBLE) {
            out.add(view.text.toString())
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                out.addAll(collectTexts(view.getChildAt(i)))
            }
        }
        return out
    }

    @Test
    fun mainMenu_displaysExactThreeActionsAndCleanHeader() {
        val header = OverlayUiFactory.createOverlayHeader(ctx, fonts, showBack = false, onBack = {}, onClose = {})
        val menu = OverlayUiFactory.showMenuContent(ctx, fonts, animationsEnabled = false, {}, {}, {})

        val headerTexts = collectTexts(header)
        assertTrue(headerTexts.contains("GreenChoice"))
        assertFalse(headerTexts.any { it.contains("Assistant") })

        val menuTexts = collectTexts(menu)
        assertEquals(
            listOf("Analyse this product", "Why this grade?", "Find sustainable product"),
            menuTexts
        )
    }

    @Test
    fun analysisResult_displaysMaterialsChipsScoreAndSavedBadge() {
        val analysis = AnalysisResult(
            score = 8.9,
            grade = "B",
            materials = listOf("Stainless Steel", "Silicone (assumed)"),
            explanation = "Durable and reusable.",
            confidence = "high",
            detectedTitle = "Cello H2O Ozone · 1 L"
        )
        val view = OverlayUiFactory.showAnalysisContent(
            ctx = ctx,
            fonts = fonts,
            animationsEnabled = false,
            analysis = analysis,
            formatNum = ::num,
            saveSucceeded = true,
            saveError = false,
            isRetryingSave = false,
            hasPendingRetrySave = false,
            onRetrySave = {},
            onWhyThisGrade = {}
        )

        val texts = collectTexts(view)
        assertTrue(texts.contains("Cello H2O Ozone · 1 L"))
        assertTrue(texts.contains("B"))
        assertTrue(texts.contains("8.9/10"))
        assertTrue(texts.contains("Sustainability score"))
        assertTrue(texts.contains("Stainless Steel"))
        assertTrue(texts.contains("Silicone (assumed)"))
        assertTrue(texts.contains("Saved to History"))
        assertTrue(texts.contains("Why this grade?"))
    }

    @Test
    fun breakdown_rendersAllFourWeightedFactorsAndEstimates() {
        val analysis = AnalysisResult(
            score = 8.9,
            grade = "B",
            materials = listOf("Stainless Steel"),
            explanation = "Durable",
            confidence = "high",
            detectedTitle = "Cello Bottle",
            materialsScore = 9.0,
            lifespanScore = 9.0,
            endOfLifeScore = 9.0,
            evidenceScore = 7.0,
            carbonKg = 2.5,
            waterLiters = 10.0
        )

        val view = OverlayUiFactory.showBreakdownContent(
            ctx = ctx,
            fonts = fonts,
            animationsEnabled = false,
            analysis = analysis,
            formatNum = ::num,
            saveSucceeded = true,
            saveError = false,
            isRetryingSave = false,
            hasPendingRetrySave = false,
            onRetrySave = {}
        )

        val texts = collectTexts(view)
        assertTrue(texts.contains("Why grade B?"))
        assertTrue(texts.contains("8.9/10"))
        assertTrue(texts.contains("Materials"))
        assertTrue(texts.contains("Lifespan & reuse"))
        assertTrue(texts.contains("End of life"))
        assertTrue(texts.contains("Evidence in listing"))
        assertTrue(texts.contains("Estimates per item"))
        assertTrue(texts.contains("CO₂ ≈ 2.5 kg"))
        assertTrue(texts.contains("Water ≈ 10 L"))
    }

    @Test
    fun comparison_showsTieSummaryAndNumberedFallbackRows() {
        val ranked = listOf(
            RankedProduct("Cello Puro Steel", "₹499", 8.2, "B", listOf("Steel"), emptyList()),
            RankedProduct("Milton Handy", "", 8.2, "B", listOf("Steel"), emptyList()),
            RankedProduct("Pigeon Inox Plus", "", 8.2, "B", listOf("Steel"), emptyList())
        )
        val view = OverlayUiFactory.showComparisonContent(ctx, fonts, ranked, ::num)

        val texts = collectTexts(view)
        assertTrue(texts.contains("3 products compared"))
        assertTrue(texts.contains("3 tied for highest score"))
        assertTrue(texts.contains("1"))
        assertTrue(texts.contains("2"))
        assertTrue(texts.contains("3"))
        assertTrue(texts.contains("Cello Puro Steel"))
        assertTrue(texts.contains("8.2/10"))
    }

    @Test
    fun gradeColors_areDistinctAcrossGrades() {
        val colors = listOf("A", "B", "C", "D", "E", "F").map { OverlayColors.gradeBadgeColor(it) }
        assertEquals(6, colors.distinct().size)
        assertNotEquals(OverlayColors.gradeBadgeColor("A"), OverlayColors.gradeBadgeColor("F"))
    }
}
