package com.greenchoice.app.network

import com.greenchoice.app.data.ScanHistoryEntity
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChatClientTest {

    private lateinit var serverSocket: ServerSocket
    private lateinit var baseUrl: String
    private val executor = Executors.newSingleThreadExecutor()

    @Volatile
    private var handler: ((String, Map<String, String>, String) -> MockHttpResponse)? = null

    data class MockHttpResponse(
        val statusCode: Int,
        val statusText: String,
        val body: String,
        val delayMs: Long = 0L
    )

    @Before
    fun startServer() {
        serverSocket = ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"))
        baseUrl = "http://127.0.0.1:${serverSocket.localPort}"
        executor.submit {
            while (!serverSocket.isClosed) {
                val client = try {
                    serverSocket.accept()
                } catch (_: Exception) {
                    break
                }
                client.use { socket ->
                    val input = BufferedInputStream(socket.getInputStream())
                    val headerLines = mutableListOf<String>()
                    val lineBuf = StringBuilder()
                    while (true) {
                        val b = input.read()
                        if (b == -1) break
                        if (b == '\n'.code) {
                            val line = lineBuf.toString().trimEnd('\r')
                            lineBuf.clear()
                            if (line.isEmpty()) break
                            headerLines.add(line)
                        } else {
                            lineBuf.append(b.toChar())
                        }
                    }

                    val requestLine = headerLines.firstOrNull().orEmpty()
                    val path = requestLine.split(" ").getOrNull(1).orEmpty()
                    val headers = linkedMapOf<String, String>()
                    for (h in headerLines.drop(1)) {
                        val idx = h.indexOf(':')
                        if (idx > 0) {
                            headers[h.substring(0, idx).trim().lowercase()] = h.substring(idx + 1).trim()
                        }
                    }
                    val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
                    val bodyBytes = ByteArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val r = input.read(bodyBytes, read, contentLength - read)
                        if (r == -1) break
                        read += r
                    }
                    val reqBody = String(bodyBytes, Charsets.UTF_8)

                    val resp = handler?.invoke(path, headers, reqBody)
                        ?: MockHttpResponse(500, "Error", "No handler")
                    if (resp.delayMs > 0) Thread.sleep(resp.delayMs)

                    val respBytes = resp.body.toByteArray(Charsets.UTF_8)
                    val out = socket.getOutputStream()
                    val rawHeaders = "HTTP/1.1 ${resp.statusCode} ${resp.statusText}\r\n" +
                        "Content-Type: application/json; charset=utf-8\r\n" +
                        "Content-Length: ${respBytes.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    try {
                        out.write(rawHeaders.toByteArray(Charsets.US_ASCII))
                        out.write(respBytes)
                        out.flush()
                    } catch (_: Exception) {
                        // Client may have timed out and closed socket
                    }
                }
            }
        }
    }

    @After
    fun stopServer() {
        try { serverSocket.close() } catch (_: Exception) {}
        executor.shutdownNow()
    }

    @Test
    fun generalQuestion_omitsProductAndSendsHeadersAndReturnsFullReply() {
        val capturedPath = AtomicReference<String>()
        val capturedKey = AtomicReference<String>()
        val capturedContentType = AtomicReference<String>()
        val capturedBody = AtomicReference<String>()

        handler = { path, headers, body ->
            capturedPath.set(path)
            capturedKey.set(headers["x-gc-key"])
            capturedContentType.set(headers["content-type"])
            capturedBody.set(body)
            MockHttpResponse(
                200,
                "OK",
                """{"reply":"Look for food-grade stainless steel or glass without plastic liners."}"""
            )
        }

        val result = ChatClient.sendChat(
            baseUrl = baseUrl,
            appKey = BackendClient.APP_KEY,
            request = ChatRequest(message = "  What should I check when buying a reusable bottle?  ")
        )

        assertTrue(result.isSuccess)
        assertEquals("Look for food-grade stainless steel or glass without plastic liners.", result.getOrThrow())
        assertEquals("/chat", capturedPath.get())
        assertEquals(BackendClient.APP_KEY, capturedKey.get())
        assertTrue(capturedContentType.get().orEmpty().startsWith("application/json"))

        val json = JSONObject(capturedBody.get())
        assertEquals("What should I check when buying a reusable bottle?", json.getString("message"))
        assertEquals(0, json.getJSONArray("history").length())
        assertFalse(json.has("product"))
    }

    @Test
    fun productRequest_mapsEntityFieldsPreservesAssumedAndAppliesLimits() {
        val longTitle = "T".repeat(600)
        val longExplanation = "E".repeat(3_500)
        val entity = ScanHistoryEntity(
            id = 42L,
            title = longTitle,
            grade = "F",
            numericScore = 2.6,
            materials = listOf("plastic (assumed)", "silicone"),
            explanation = longExplanation,
            confidence = null,
            scannedAt = 123_456L
        )

        val request = ChatRequest(
            message = "Why did this bottle get an F?",
            history = (1..8).map { idx ->
                ChatHistoryTurn(
                    role = if (idx % 2 == 1) "user" else "assistant",
                    content = "Turn $idx " + "x".repeat(2_200)
                )
            },
            product = ChatProductContext.fromEntity(entity)
        )

        val json = ChatClient.buildRequestJson(request)

        // Original entity untouched
        assertEquals(600, entity.title.length)
        assertEquals(3_500, entity.explanation.length)

        val history = json.getJSONArray("history")
        assertEquals(6, history.length())
        assertTrue(history.getJSONObject(0).getString("content").startsWith("Turn 3 "))
        assertEquals(2_000, history.getJSONObject(0).getString("content").length)
        assertTrue(history.getJSONObject(5).getString("content").startsWith("Turn 8 "))

        val prod = json.getJSONObject("product")
        assertEquals(500, prod.getString("title").length)
        assertEquals("F", prod.getString("grade"))
        assertEquals(2.6, prod.getDouble("score"), 0.001)
        assertEquals("plastic (assumed)", prod.getJSONArray("materials").getString(0))
        assertEquals("silicone", prod.getJSONArray("materials").getString(1))
        assertEquals(3_000, prod.getString("explanation").length)
        assertFalse(prod.has("confidence"))
    }

    @Test
    fun http429_returnsBusyMessage() {
        handler = { _, _, _ -> MockHttpResponse(429, "Too Many Requests", """{"error":"rate limit"}""") }

        val result = ChatClient.sendChat(baseUrl, "k", ChatRequest("Hi"))
        val ex = result.exceptionOrNull() as ChatException
        assertTrue(ex is ChatException.RateLimited)
        assertTrue(ex.isRateLimited)
        assertEquals("Chat is busy. Please try again later.", ex.userMessage)
    }

    @Test
    fun http404_returnsUnavailable() {
        handler = { _, _, _ -> MockHttpResponse(404, "Not Found", "Not Found") }

        val result = ChatClient.sendChat(baseUrl, "k", ChatRequest("Hi"))
        val ex = result.exceptionOrNull() as ChatException
        assertTrue(ex is ChatException.Unavailable)
        assertEquals("Chat is currently unavailable.", ex.userMessage)
    }

    @Test
    fun htmlErrorBody_returnsReadableErrorWithoutRawHtml() {
        handler = { _, _, _ -> MockHttpResponse(502, "Bad Gateway", "<html><body><h1>502 Bad Gateway</h1></body></html>") }

        val result = ChatClient.sendChat(baseUrl, "k", ChatRequest("Hi"))
        val ex = result.exceptionOrNull() as ChatException
        assertFalse(ex.userMessage.contains("<html>"))
        assertTrue(ex.userMessage.contains("502"))
    }

    @Test
    fun emptyOrMalformed200_returnsInvalidResponse() {
        handler = { _, _, _ -> MockHttpResponse(200, "OK", """{"wrongKey":"hi"}""") }

        val result = ChatClient.sendChat(baseUrl, "k", ChatRequest("Hi"))
        assertTrue(result.exceptionOrNull() is ChatException.InvalidResponse)
    }

    @Test
    fun timeout_returnsTimeoutError() {
        handler = { _, _, _ -> MockHttpResponse(200, "OK", """{"reply":"late"}""", delayMs = 600) }

        val result = ChatClient.sendChat(
            baseUrl = baseUrl,
            appKey = "k",
            request = ChatRequest("Hi"),
            connectTimeoutMs = 200,
            readTimeoutMs = 150
        )
        assertTrue(result.exceptionOrNull() is ChatException.Timeout)
    }
}
