package com.greenchoice.app.network

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AnalysisResult(
    val score: Double,
    val grade: String,
    val materials: List<String>,
    val explanation: String,
    val confidence: String,
    val detectedTitle: String = "",
    val materialsScore: Double? = null,
    val lifespanScore: Double? = null,
    val endOfLifeScore: Double? = null,
    val evidenceScore: Double? = null,
    val carbonKg: Double? = null,
    val waterLiters: Double? = null
)

class NoProductException : Exception("No single product found on screen")

object BackendClient {
    // Reached through `adb reverse tcp:5000 tcp:5000` (USB), so localhost = your laptop.
    const val BASE_URL = "https://greenchoice-ai-sustainable-extension.onrender.com"
    const val APP_KEY = "BRbzsg14Hzv5ZHr99H6vcAeysmGX7sQX"

    fun analyze(
        title: String,
        description: String = "",
        url: String = "",
        material: String = ""
    ): Result<AnalysisResult> = post(
        "/analyze",
        JSONObject()
            .put("title", title)
            .put("description", description)
            .put("url", url)
            .put("material", material)
    )

    fun analyzeText(screenText: String): Result<AnalysisResult> =
        post("/analyze_text", JSONObject().put("screen_text", screenText))
    
    private fun JSONObject.numberOrNull(name: String): Double? =
        if (has(name) && !isNull(name)) optDouble(name) else null

    /** Blocking call: run it off the main thread. */
    private fun post(path: String, body: JSONObject): Result<AnalysisResult> {
        val conn = URL(BASE_URL + path).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 100_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("X-GC-Key", APP_KEY)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code == 422 && text.contains("no_product")) {
                return Result.failure(NoProductException())
            }
            if (code !in 200..299) {
                return Result.failure(Exception("Backend returned $code: ${text.take(200)}"))
            }

            val j = JSONObject(text)
            val mats = j.optJSONArray("materials")
            Result.success(
                AnalysisResult(
                    score = j.optDouble("numericScore"),
                    grade = j.optString("grade"),
                    materials = List(mats?.length() ?: 0) { mats!!.getString(it) },
                    explanation = j.optString("explanation"),
                    confidence = j.optString("confidence"),
                    // detectedTitle = j.optString("detectedTitle")
                    detectedTitle = j.optString("detectedTitle"),
                    materialsScore = j.optJSONObject("factors")?.numberOrNull("materials"),
                    lifespanScore = j.optJSONObject("factors")?.numberOrNull("lifespan"),
                    endOfLifeScore = j.optJSONObject("factors")?.numberOrNull("endOfLife"),
                    evidenceScore = j.optJSONObject("factors")?.numberOrNull("evidence"),
                    carbonKg = j.numberOrNull("carbonFootprintKg"),
                    waterLiters = j.numberOrNull("waterUsageLiters")
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn.disconnect()
        }
    }
}