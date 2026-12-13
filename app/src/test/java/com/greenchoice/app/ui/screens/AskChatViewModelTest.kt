package com.greenchoice.app.ui.screens

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.greenchoice.app.data.PendingScanSave
import com.greenchoice.app.data.ScanHistoryDatabase
import com.greenchoice.app.data.ScanHistoryRepository
import com.greenchoice.app.network.ActiveChatCall
import com.greenchoice.app.network.AnalysisResult
import com.greenchoice.app.network.ChatException
import com.greenchoice.app.network.ChatRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AskChatViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: ScanHistoryDatabase
    private lateinit var repository: ScanHistoryRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ScanHistoryDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor { it.run() }
            .setTransactionExecutor { it.run() }
            .build()
        repository = ScanHistoryRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun generalQuestion_andFollowUp_sendExactHistoryWithoutDuplicatingCurrentQuestion() = runTest(testDispatcher) {
        val sentRequests = mutableListOf<ChatRequest>()
        var counter = 0
        val vm = AskChatViewModel(
            loadProductById = { repository.getScanById(it) },
            sendChatRequest = { req, _ ->
                sentRequests.add(req)
                counter++
                Result.success("Reply $counter")
            },
            ioDispatcher = testDispatcher
        )

        vm.sendMessage("What should I check?")
        advanceUntilIdle()

        assertEquals(1, sentRequests.size)
        assertNull(sentRequests[0].product)
        assertTrue(sentRequests[0].history.isEmpty())
        assertEquals("What should I check?", sentRequests[0].message)

        vm.sendMessage("What about steel?")
        advanceUntilIdle()

        assertEquals(2, sentRequests.size)
        val secondReq = sentRequests[1]
        assertEquals("What about steel?", secondReq.message)
        assertEquals(2, secondReq.history.size)
        assertEquals("user", secondReq.history[0].role)
        assertEquals("What should I check?", secondReq.history[0].content)
        assertEquals("assistant", secondReq.history[1].role)
        assertEquals("Reply 1", secondReq.history[1].content)
        assertEquals(4, vm.uiState.value.messages.size)
    }

    @Test
    fun savedProductQuestion_preservesAssumedAndLeavesRoomUnchanged() = runTest(testDispatcher) {
        val originalTimestamp = 1_700_000_000_000L
        val scanId = runBlocking {
            repository.saveScan(
                PendingScanSave.fromAnalysis(
                    AnalysisResult(
                        score = 2.6,
                        grade = "F",
                        materials = listOf("plastic (assumed)"),
                        explanation = "Single-use plastic body.",
                        confidence = "low",
                        detectedTitle = "Fancy Water Bottles"
                    ),
                    scannedAt = originalTimestamp
                )!!
            ).getOrThrow()
        }

        val sentRequests = mutableListOf<ChatRequest>()
        val vm = AskChatViewModel(
            loadProductById = { repository.getScanById(it) },
            sendChatRequest = { req, _ ->
                sentRequests.add(req)
                Result.success("It received an F due to single-use plastic.")
            },
            ioDispatcher = testDispatcher
        )

        vm.selectSavedProduct(scanId)
        advanceUntilIdle()
        assertEquals("Fancy Water Bottles", vm.uiState.value.selectedProduct?.title)
        assertTrue(sentRequests.isEmpty()) // Zero network calls on opening Ask!

        vm.sendMessage("Why did this bottle get an F?")
        advanceUntilIdle()

        assertEquals(1, sentRequests.size)
        val sentProduct = sentRequests[0].product
        assertNotNull(sentProduct)
        assertEquals(listOf("plastic (assumed)"), sentProduct?.materials)
        assertEquals(2.6, sentProduct!!.score!!, 0.001)

        // Room record & timestamp untouched
        val all = runBlocking { repository.observeAllScans().first() }
        assertEquals(1, all.size)
        assertEquals(originalTimestamp, all[0].scannedAt)
    }

    @Test
    fun retryAfter429_doesNotAutoRetryAndDoesNotDuplicateUserBubble() = runTest(testDispatcher) {
        var attempts = 0
        val vm = AskChatViewModel(
            loadProductById = { repository.getScanById(it) },
            sendChatRequest = { _, _ ->
                attempts++
                if (attempts == 1) {
                    Result.failure(ChatException.RateLimited())
                } else {
                    Result.success("Recovered reply")
                }
            },
            ioDispatcher = testDispatcher
        )

        vm.sendMessage("Is bamboo sustainable?")
        advanceUntilIdle()

        assertEquals(1, attempts)
        assertEquals("Chat is busy. Please try again later.", vm.uiState.value.errorMessage)
        assertEquals(1, vm.uiState.value.messages.size)
        assertFalse(vm.uiState.value.messages[0].isCompleted)
        assertNotNull(vm.uiState.value.pendingRetryRequest)

        vm.retryLastMessage()
        advanceUntilIdle()

        assertEquals(2, attempts)
        assertNull(vm.uiState.value.errorMessage)
        assertEquals(2, vm.uiState.value.messages.size) // User bubble NOT duplicated!
        assertEquals("Is bamboo sustainable?", vm.uiState.value.messages[0].text)
        assertTrue(vm.uiState.value.messages[0].isCompleted)
        assertEquals("Recovered reply", vm.uiState.value.messages[1].text)
    }

    @Test
    fun slowRequestSetsSlowFlag_andSwitchingProductsCancelsLateReply() = runTest(testDispatcher) {
        val scan1 = runBlocking {
            repository.saveScan(
                PendingScanSave.fromAnalysis(
                    AnalysisResult(8.0, "A", listOf("Steel"), "Good", "High", "Bottle One"),
                    scannedAt = 1_000L
                )!!
            ).getOrThrow()
        }
        val scan2 = runBlocking {
            repository.saveScan(
                PendingScanSave.fromAnalysis(
                    AnalysisResult(4.0, "D", listOf("Plastic"), "Fair", "Medium", "Bottle Two"),
                    scannedAt = 2_000L
                )!!
            ).getOrThrow()
        }

        val firstGate = CompletableDeferred<Result<String>>()
        val calls = mutableListOf<ActiveChatCall>()

        val vm = AskChatViewModel(
            loadProductById = { repository.getScanById(it) },
            sendChatRequest = { req, call ->
                calls.add(call)
                if (req.product?.title == "Bottle One") {
                    firstGate.await()
                } else {
                    Result.success("Answer for Bottle Two")
                }
            },
            ioDispatcher = testDispatcher,
            slowThresholdMs = 4_000L
        )

        vm.selectSavedProduct(scan1)
        advanceUntilIdle()
        vm.sendMessage("Tell me about Bottle One")
        advanceTimeBy(4_100L)

        assertTrue(vm.uiState.value.isSending)
        assertTrue(vm.uiState.value.isSlow)

        // Switch product mid-request
        vm.selectSavedProduct(scan2)
        advanceUntilIdle()

        assertTrue(calls[0].isCancelled())
        assertEquals("Bottle Two", vm.uiState.value.selectedProduct?.title)
        assertTrue(vm.uiState.value.messages.isEmpty())

        // Complete stale call late -> must NOT appear in Bottle Two's conversation
        firstGate.complete(Result.success("Stale reply for Bottle One"))
        advanceUntilIdle()

        assertTrue(vm.uiState.value.messages.isEmpty())
    }

    @Test
    fun missingScanId_showsNoticeAndAllowsGeneralChat() = runTest(testDispatcher) {
        val vm = AskChatViewModel(
            loadProductById = { repository.getScanById(it) },
            sendChatRequest = { _, _ -> Result.success("General reply") },
            ioDispatcher = testDispatcher
        )

        vm.selectSavedProduct(9999L)
        advanceUntilIdle()

        assertNull(vm.uiState.value.selectedProduct)
        assertNotNull(vm.uiState.value.unavailableNotice)

        vm.sendMessage("General question")
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.messages.size)
    }
}
