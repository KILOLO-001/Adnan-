package com.example.ui.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.formatNaira
import com.example.model.ServicePlan
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "AdnanAiAssistantVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
)

sealed interface AiResponseState {
    data object Idle : AiResponseState
    data object Loading : AiResponseState
    data class Streaming(val text: String) : AiResponseState
    data class Success(val text: String) : AiResponseState
    data class Error(val message: String) : AiResponseState
}

class AdnanAiAssistantViewModel : ViewModel() {

    private val sharedSystemInstruction: Content by lazy {
        content {
            text(
                """
                You are Adnan AI, the helpful Nigerian VTU & digital services assistant inside the Adnan Data app.
                Help customers:
                1. Pick the best value MTN, Airtel, Glo, or 9mobile data bundles, airtime, electricity bills (IKEDC, EKEDC, AEDC, IBEDC, etc.), DStv/GOtv/Startimes bouquets, or WAEC/NECO/JAMB exam PINs.
                2. Troubleshoot common VTU issues clearly (e.g., DStv/GOtv E16 signal reset after renewal, prepaid electricity meter 20-digit token entry, bank transfer DVA via Paystack/Monnify, or checking receipts in History).
                3. Keep answers concise, accurate, friendly, and formatted in Nigerian Naira (₦). Never invent fake transaction IDs or secret keys, and remind users never to share their 4-digit transaction PIN.
                """.trimIndent()
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction,
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW or higher (MINIMAL throws HTTP 400).
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val conversationHistory = mutableListOf<Content>()
    private var activeJob: Job? = null
    private var lastFailedPrompt: String? = null
    private var lastCatalogContext: String = ""

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _responseState = MutableStateFlow<AiResponseState>(AiResponseState.Idle)
    val responseState: StateFlow<AiResponseState> = _responseState.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun sendPrompt(
        userText: String,
        plans: List<ServicePlan>,
        walletBalanceKobo: Long?,
    ) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) return

        activeJob?.cancel()
        lastFailedPrompt = trimmed
        lastCatalogContext = buildCatalogContext(plans, walletBalanceKobo)

        val userUiMsg = AiChatMessage(
            id = "u_${System.currentTimeMillis()}_${_messages.value.size}",
            isUser = true,
            text = trimmed,
        )
        _messages.value = _messages.value + userUiMsg
        launchInference(promptText = trimmed, catalogContext = lastCatalogContext)
    }

    fun retryLastPrompt() {
        val prompt = lastFailedPrompt ?: return
        activeJob?.cancel()
        launchInference(promptText = prompt, catalogContext = lastCatalogContext)
    }

    fun clearConversation() {
        activeJob?.cancel()
        conversationHistory.clear()
        lastFailedPrompt = null
        _messages.value = emptyList()
        _responseState.value = AiResponseState.Idle
    }

    private fun launchInference(promptText: String, catalogContext: String) {
        activeJob = viewModelScope.launch {
            _responseState.value = AiResponseState.Loading
            val promptWithContext = if (conversationHistory.isEmpty() && catalogContext.isNotBlank()) {
                "$catalogContext\n\nCustomer question: $promptText"
            } else {
                promptText
            }

            try {
                val historySnapshot = conversationHistory.toList()
                val replyText = runWithFallback { model ->
                    _responseState.value = AiResponseState.Loading
                    val chat = model.startChat(history = historySnapshot)
                    val buffer = StringBuilder()
                    chat.sendMessageStream(promptWithContext).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _responseState.value = AiResponseState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }

                if (replyText.isNotBlank()) {
                    conversationHistory.add(content("user") { text(promptWithContext) })
                    conversationHistory.add(content("model") { text(replyText) })
                    _messages.value = _messages.value + AiChatMessage(
                        id = "m_${System.currentTimeMillis()}_${_messages.value.size}",
                        isUser = false,
                        text = replyText,
                    )
                    _responseState.value = AiResponseState.Success(replyText)
                    lastFailedPrompt = null
                } else {
                    _responseState.value = AiResponseState.Error("Adnan AI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI inference timed out after primary and fallback attempts", e)
                _responseState.value = AiResponseState.Error(
                    "Request timed out. Please check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI inference failed", e)
                _responseState.value = AiResponseState.Error(
                    e.localizedMessage ?: "Failed to reach Adnan AI. Please try again."
                )
            }
        }
    }

    private fun buildCatalogContext(plans: List<ServicePlan>, walletBalanceKobo: Long?): String {
        val activePlans = plans.filter { it.active }.take(30)
        val balanceLine = walletBalanceKobo?.let { "Customer Wallet Balance: ${formatNaira(it)}" } ?: ""
        val catalogLines = if (activePlans.isEmpty()) {
            "Catalog: Standard MTN, Airtel, Glo, 9mobile data & airtime, DisCo electricity, DStv/GOtv/Startimes, WAEC/NECO/JAMB."
        } else {
            activePlans.joinToString("\n") { plan ->
                "- [${plan.category}] ${plan.networkOrBiller} ${plan.name} (${plan.validity}) = ${formatNaira(plan.sellingPriceKobo)} via ${plan.provider}"
            }
        }
        return buildString {
            appendLine("Live Adnan Data Context (non-sensitive):")
            if (balanceLine.isNotEmpty()) appendLine(balanceLine)
            append(catalogLines)
        }
    }
}
