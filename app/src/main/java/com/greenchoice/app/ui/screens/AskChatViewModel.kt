package com.greenchoice.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.greenchoice.app.data.ScanHistoryEntity
import com.greenchoice.app.data.ScanHistoryRepository
import com.greenchoice.app.network.ActiveChatCall
import com.greenchoice.app.network.ChatClient
import com.greenchoice.app.network.ChatException
import com.greenchoice.app.network.ChatHistoryTurn
import com.greenchoice.app.network.ChatProductContext
import com.greenchoice.app.network.ChatRequest
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AskChatMessage(
    val id: String,
    val text: String,
    val isFromUser: Boolean,
    val isCompleted: Boolean
)

data class AskChatUiState(
    val selectedScanId: Long? = null,
    val selectedProduct: ChatProductContext? = null,
    val unavailableNotice: String? = null,
    val messages: List<AskChatMessage> = emptyList(),
    val inputText: String = "",
    val isSending: Boolean = false,
    val isSlow: Boolean = false,
    val errorMessage: String? = null,
    val pendingRetryRequest: ChatRequest? = null,
    val generation: Long = 0L
)

class AskChatViewModel(
    private val loadProductById: suspend (Long) -> ScanHistoryEntity?,
    private val sendChatRequest: suspend (ChatRequest, ActiveChatCall) -> Result<String>,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val slowThresholdMs: Long = 4_000L
) : ViewModel() {

    private val _uiState = MutableStateFlow(AskChatUiState())
    val uiState: StateFlow<AskChatUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var activeCall: ActiveChatCall? = null
    private var messageCounter = 0L

    private fun nextId(): String {
        messageCounter += 1L
        return "chat_${System.currentTimeMillis()}_$messageCounter"
    }

    fun onInputChanged(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun dismissUnavailableNotice() {
        _uiState.update { it.copy(unavailableNotice = null) }
    }

    fun selectSavedProduct(scanId: Long) {
        val current = _uiState.value
        if (current.selectedScanId == scanId && current.selectedProduct != null) {
            return
        }

        cancelInFlight()
        val nextGen = _uiState.value.generation + 1L
        _uiState.value = AskChatUiState(
            selectedScanId = scanId,
            generation = nextGen
        )

        viewModelScope.launch {
            val entity = try {
                withContext(ioDispatcher) { loadProductById(scanId) }
            } catch (_: Exception) {
                null
            }

            if (_uiState.value.generation != nextGen) return@launch

            if (entity != null) {
                _uiState.update {
                    it.copy(
                        selectedScanId = entity.id,
                        selectedProduct = ChatProductContext.fromEntity(entity),
                        unavailableNotice = null
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        selectedScanId = null,
                        selectedProduct = null,
                        unavailableNotice = "This saved scan is no longer available. You can continue with general chat."
                    )
                }
            }
        }
    }

    fun removeProduct() {
        cancelInFlight()
        _uiState.update {
            AskChatUiState(
                generation = it.generation + 1L
            )
        }
    }

    fun clearChat() {
        cancelInFlight()
        _uiState.update {
            AskChatUiState(
                selectedScanId = it.selectedScanId,
                selectedProduct = it.selectedProduct,
                unavailableNotice = it.unavailableNotice,
                generation = it.generation + 1L
            )
        }
    }

    fun sendMessage(rawText: String = _uiState.value.inputText) {
        val state = _uiState.value
        if (state.isSending) return

        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return

        if (trimmed.length > ChatClient.MAX_MESSAGE_CHARS) {
            _uiState.update {
                it.copy(errorMessage = "Please keep your question under ${ChatClient.MAX_MESSAGE_CHARS} characters.")
            }
            return
        }

        // Only completed prior turns belong in history; current question, errors, and welcome are excluded.
        val completedHistory = state.messages
            .filter { it.isCompleted }
            .takeLast(ChatClient.MAX_HISTORY_TURNS)
            .map { msg ->
                ChatHistoryTurn(
                    role = if (msg.isFromUser) "user" else "assistant",
                    content = msg.text.take(ChatClient.MAX_HISTORY_CONTENT_CHARS)
                )
            }

        val request = ChatRequest(
            message = trimmed,
            history = completedHistory,
            product = state.selectedProduct
        )

        val userBubble = AskChatMessage(
            id = nextId(),
            text = trimmed,
            isFromUser = true,
            isCompleted = false
        )

        val requestGen = state.generation
        _uiState.update {
            it.copy(
                messages = it.messages + userBubble,
                inputText = "",
                isSending = true,
                isSlow = false,
                errorMessage = null,
                pendingRetryRequest = request
            )
        }

        executeRequest(request = request, requestGen = requestGen, userBubbleId = userBubble.id)
    }

    fun retryLastMessage() {
        val state = _uiState.value
        if (state.isSending) return
        val retryRequest = state.pendingRetryRequest ?: return
        val failedUserBubbleId = state.messages.lastOrNull { it.isFromUser && !it.isCompleted }?.id

        _uiState.update {
            it.copy(
                isSending = true,
                isSlow = false,
                errorMessage = null
            )
        }

        executeRequest(
            request = retryRequest,
            requestGen = state.generation,
            userBubbleId = failedUserBubbleId
        )
    }

    private fun executeRequest(
        request: ChatRequest,
        requestGen: Long,
        userBubbleId: String?
    ) {
        val call = ActiveChatCall()
        activeCall = call
        activeJob = viewModelScope.launch {
            val slowJob = launch {
                delay(slowThresholdMs)
                if (_uiState.value.generation == requestGen && _uiState.value.isSending) {
                    _uiState.update { it.copy(isSlow = true) }
                }
            }

            val result = try {
                withContext(ioDispatcher) { sendChatRequest(request, call) }
            } finally {
                slowJob.cancel()
            }

            if (_uiState.value.generation != requestGen || call.isCancelled()) {
                return@launch
            }

            activeCall = null
            activeJob = null

            result.fold(
                onSuccess = { reply ->
                    val updatedHistory = _uiState.value.messages.map { msg ->
                        if (msg.id == userBubbleId) msg.copy(isCompleted = true) else msg
                    } + AskChatMessage(
                        id = nextId(),
                        text = reply,
                        isFromUser = false,
                        isCompleted = true
                    )
                    _uiState.update {
                        it.copy(
                            messages = updatedHistory,
                            isSending = false,
                            isSlow = false,
                            errorMessage = null,
                            pendingRetryRequest = null
                        )
                    }
                },
                onFailure = { error ->
                    val readable = (error as? ChatException)?.userMessage
                        ?: error.message?.takeIf { it.isNotBlank() }
                        ?: "Could not reach chat service. Please try again."
                    _uiState.update {
                        it.copy(
                            isSending = false,
                            isSlow = false,
                            errorMessage = readable,
                            pendingRetryRequest = request
                        )
                    }
                }
            )
        }
    }

    private fun cancelInFlight() {
        activeCall?.cancel()
        activeCall = null
        activeJob?.cancel()
        activeJob = null
    }

    override fun onCleared() {
        cancelInFlight()
        super.onCleared()
    }

    companion object {
        fun factory(repository: ScanHistoryRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AskChatViewModel(
                        loadProductById = { id -> repository.getScanById(id) },
                        sendChatRequest = { req, call -> ChatClient.sendChat(req, call) }
                    ) as T
                }
            }
    }
}
