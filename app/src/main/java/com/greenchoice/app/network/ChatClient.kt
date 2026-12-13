package com.greenchoice.app.network

import com.greenchoice.app.data.ScanHistoryEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

data class ChatHistoryTurn(
    val role: String,
    val content: String
)

data class ChatProductContext(
    val title: String,
    val grade: String? = null,
    val score: Double? = null,
    val materials: List<String> = emptyList(),
    val confidence: String? = null,
    val explanation: String? = null
) {
    companion object {
        fun fromEntity(entity: ScanHistoryEntity): ChatProductContext = ChatProductContext(
            title = entity.title,
            grade = entity.grade,
            score = entity.numericScore,
            materials = entity.materials,
            confidence = entity.confidence,
            explanation = entity.explanation
        )
    }
}

data class ChatRequest(
    val message: String,
    val history: List<ChatHistoryTurn> = emptyList(),
    val product: ChatProductContext? = null
)

sealed class ChatException(
    val userMessage: String,
    val isRateLimited: Boolean = false
) : Exception(userMessage) {
    class ValidationError(msg: String) : ChatException(msg)
    class Offline : ChatException("You appear to be offline. Check your connection and try again.")
    class Timeout : ChatException("The request timed out. Please try again.")
    class RateLimited : ChatException("Chat is busy. Please try again later.", isRateLimited = true)
    class Unavailable : ChatException("Chat is currently unavailable.")
    class ServerError(msg: String) : ChatException(msg)
    class InvalidResponse(msg: String) : ChatException(msg)
}

class ActiveChatCall {
    @Volatile
    private var connection: HttpURLConnection? = null

    @Volatile
    private var cancelled = false

    internal fun attach(conn: HttpURLConnection) {
        connection = conn
        if (cancelled) {
            try { conn.disconnect() } catch (_: Exception) {}
        }
    }

    fun cancel() {
        cancelled = true
        try { connection?.disconnect() } catch (_: Exception) {}
    }

    fun isCancelled(): Boolean = cancelled
}

object ChatClient {

    const val MAX_MESSAGE_CHARS = 1_000
    const val MAX_HISTORY_TURNS = 6
    const val MAX_HISTORY_CONTENT_CHARS = 2_000
    const val MAX_PRODUCT_TITLE_CHARS = 500
    const val MAX_PRODUCT_GRADE_CHARS = 20
    const val MAX_PRODUCT_CONFIDENCE_CHARS = 50
    const val MAX_PRODUCT_EXPLANATION_CHARS = 3_000
    const val MAX_PRODUCT_MATERIALS = 20
    const val MAX_PRODUCT_MATERIAL_CHARS = 150

    fun buildRequestJson(request: ChatRequest): JSONObject {
        val cleanMessage = request.message.trim().take(MAX_MESSAGE_CHARS)
        require(cleanMessage.isNotEmpty()) { "Please enter a question first." }

        val historyArray = JSONArray()
        request.history
            .asSequence()
            .filter { it.role == "user" || it.role == "assistant" }
            .map { it.role to it.content.trim().take(MAX_HISTORY_CONTENT_CHARS) }
            .filter { (_, content) -> content.isNotEmpty() }
            .toList()
            .takeLast(MAX_HISTORY_TURNS)
            .forEach { (role, content) ->
                historyArray.put(
                    JSONObject()
                        .put("role", role)
                        .put("content", content)
                )
            }

        val root = JSONObject()
            .put("message", cleanMessage)
            .put("history", historyArray)

        request.product?.let { product ->
            val cleanTitle = product.title.trim().take(MAX_PRODUCT_TITLE_CHARS)
            if (cleanTitle.isNotEmpty()) {
                val productJson = JSONObject().put("title", cleanTitle)

                product.grade?.trim()?.take(MAX_PRODUCT_GRADE_CHARS)?.takeIf { it.isNotEmpty() }?.let {
                    productJson.put("grade", it)
                }

                product.score?.takeIf { it.isFinite() && it in 0.0..10.0 }?.let {
                    productJson.put("score", it)
                }

                val cleanMaterials = product.materials
                    .map { it.trim().take(MAX_PRODUCT_MATERIAL_CHARS) }
                    .filter { it.isNotEmpty() }
                    .take(MAX_PRODUCT_MATERIALS)
                if (cleanMaterials.isNotEmpty()) {
                    val matArr = JSONArray()
                    cleanMaterials.forEach { matArr.put(it) }
                    productJson.put("materials", matArr)
                }

                product.confidence?.trim()?.take(MAX_PRODUCT_CONFIDENCE_CHARS)?.takeIf { it.isNotEmpty() }?.let {
                    productJson.put("confidence", it)
                }

                product.explanation?.trim()?.take(MAX_PRODUCT_EXPLANATION_CHARS)?.takeIf { it.isNotEmpty() }?.let {
                    productJson.put("explanation", it)
                }

                root.put("product", productJson)
            }
        }

        return root
    }

    /** Blocking call: run off the main thread. */
    fun sendChat(
        request: ChatRequest,
        callHandle: ActiveChatCall? = null
    ): Result<String> = sendChat(
        baseUrl = BackendClient.BASE_URL,
        appKey = BackendClient.APP_KEY,
        request = request,
        callHandle = callHandle
    )

    internal fun sendChat(
        baseUrl: String,
        appKey: String,
        request: ChatRequest,
        callHandle: ActiveChatCall? = null,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 100_000
    ): Result<String> {
        val body = try {
            buildRequestJson(request)
        } catch (e: IllegalArgumentException) {
            return Result.failure(ChatException.ValidationError(e.message ?: "Invalid question."))
        }

        val endpoint = baseUrl.trimEnd('/') + "/chat"
        val conn = try {
            (URL(endpoint).openConnection() as HttpURLConnection)
        } catch (_: Exception) {
            return Result.failure(ChatException.ServerError("Could not connect to chat service."))
        }

        callHandle?.attach(conn)

        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = readTimeoutMs
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("X-GC-Key", appKey)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""

            if (callHandle?.isCancelled() == true) {
                return Result.failure(ChatException.ServerError("Request cancelled."))
            }

            when {
                code == 429 -> Result.failure(ChatException.RateLimited())
                code == 404 -> Result.failure(ChatException.Unavailable())
                code !in 200..299 -> Result.failure(ChatException.ServerError(readableHttpError(code, text)))
                else -> parseReply(text)
            }
        } catch (_: SocketTimeoutException) {
            Result.failure(ChatException.Timeout())
        } catch (_: UnknownHostException) {
            Result.failure(ChatException.Offline())
        } catch (_: ConnectException) {
            Result.failure(ChatException.Offline())
        } catch (_: NoRouteToHostException) {
            Result.failure(ChatException.Offline())
        } catch (_: IOException) {
            if (callHandle?.isCancelled() == true) {
                Result.failure(ChatException.ServerError("Request cancelled."))
            } else {
                Result.failure(ChatException.Offline())
            }
        } catch (_: Exception) {
            Result.failure(ChatException.ServerError("Could not reach chat service. Please try again."))
        } finally {
            conn.disconnect()
        }
    }

    private fun parseReply(rawBody: String): Result<String> {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(ChatException.InvalidResponse("Received an empty response. Please try again."))
        }
        return try {
            val json = JSONObject(trimmed)
            if (!json.has("reply") || json.isNull("reply")) {
                return Result.failure(ChatException.InvalidResponse("Received an empty reply. Please try again."))
            }
            val reply = json.optString("reply").trim()
            if (reply.isEmpty()) {
                Result.failure(ChatException.InvalidResponse("Received an empty reply. Please try again."))
            } else {
                Result.success(reply)
            }
        } catch (_: Exception) {
            Result.failure(ChatException.InvalidResponse("Received an unexpected response from the server. Please try again."))
        }
    }

    private fun readableHttpError(code: Int, rawBody: String): String {
        val trimmed = rawBody.trim()
        if (trimmed.startsWith("{")) {
            try {
                val json = JSONObject(trimmed)
                val serverMsg = json.optString("error").ifBlank { json.optString("message") }.trim()
                if (serverMsg.isNotEmpty() && !looksLikeHtml(serverMsg)) {
                    return serverMsg.take(200)
                }
            } catch (_: Exception) {}
        }
        return if (code >= 500) {
            "Chat server is temporarily unavailable (error $code). Please try again."
        } else {
            "Chat request could not be completed (error $code). Please try again."
        }
    }

    private fun looksLikeHtml(text: String): Boolean =
        text.contains("<html", ignoreCase = true) ||
            text.contains("<!doctype", ignoreCase = true) ||
            text.contains("<body", ignoreCase = true)
}
