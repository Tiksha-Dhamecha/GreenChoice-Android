package com.greenchoice.app.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ScanFormatters {

    private val listDateFormatter = DateTimeFormatter.ofPattern("MMM d · h:mm a", Locale.getDefault())
    private val detailDateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.getDefault())

    fun formatListTimestamp(epochMillis: Long): String {
        val dt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        return listDateFormatter.format(dt)
    }

    fun formatDetailTimestamp(epochMillis: Long): String {
        val dt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        return detailDateFormatter.format(dt)
    }

    fun formatScore(score: Double): String {
        if (score.isNaN()) return "—"
        return if (score % 1.0 == 0.0) {
            score.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", score)
        }
    }

    fun formatGradeBadge(grade: String): String {
        val trimmed = grade.trim()
        return if (trimmed.startsWith("Grade", ignoreCase = true)) {
            trimmed
        } else {
            "Grade $trimmed"
        }
    }
}
