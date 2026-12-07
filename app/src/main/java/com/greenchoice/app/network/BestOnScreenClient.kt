package com.greenchoice.app.network

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class ScreenLine(val id: Int, val x: Int, val y: Int, val text: String)

data class RankedProduct(
    val title: String,
    val price: String,
    val score: Double,
    val grade: String,
    val materials: List<String>,
    val lineIds: List<Int>,
    val screen: Int = 1
)

class NotEnoughProductsException : Exception("Only one product visible")

object BestOnScreenClient {

    /** One screen. Blocking: run off the main thread. Ranked best first. */
    fun rank(lines: List<ScreenLine>): Result<List<RankedProduct>> =
        post("/best_on_screen", JSONObject().put("lines", linesJson(lines)))

    /** Several screens captured while scrolling. */
    fun rankAcross(screens: List<List<ScreenLine>>): Result<List<RankedProduct>> {
        val arr = JSONArray()
        screens.forEach { arr.put(JSONObject().put("lines", linesJson(it))) }
        return post("/best_across_screens", JSONObject().put("screens", arr))
    }

    private fun linesJson(lines: List<ScreenLine>): JSONArray {
        val arr = JSONArray()
        lines.forEach {
            arr.put(JSONObject().put("id", it.id).put("x", it.x).put("y", it.y).put("text", it.text))
        }
        return arr
    }

    private fun post(path: String, body: JSONObject): Result<List<RankedProduct>> {
        val conn = URL(BackendClient.BASE_URL + path).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 100_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("X-GC-Key", BackendClient.APP_KEY)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code == 422 && text.contains("not_enough_products")) {
                return Result.failure(NotEnoughProductsException())
            }
            if (code == 422 && text.contains("no_product")) {
                return Result.failure(NoProductException())
            }
            if (code !in 200..299) {
                return Result.failure(Exception("Backend returned $code: ${text.take(200)}"))
            }

            val ranked = JSONObject(text).getJSONArray("ranked")
            val out = ArrayList<RankedProduct>()
            for (i in 0 until ranked.length()) {
                val o = ranked.getJSONObject(i)
                val mats = o.optJSONArray("materials")
                val ids = o.optJSONArray("lineIds")
                out.add(
                    RankedProduct(
                        title = o.optString("title"),
                        price = o.optString("price"),
                        score = o.optDouble("numericScore"),
                        grade = o.optString("grade"),
                        materials = List(mats?.length() ?: 0) { mats!!.optString(it) },
                        lineIds = List(ids?.length() ?: 0) { ids!!.optInt(it) },
                        screen = o.optInt("screen", 1)
                    )
                )
            }
            Result.success(out)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn.disconnect()
        }
    }
}