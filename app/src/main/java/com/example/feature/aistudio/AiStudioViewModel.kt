package com.example.feature.aistudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.repository.AppContainer
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

private const val TAG = "AiStudioViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val DEEP_THINKING_TIMEOUT_MS = 55_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

enum class ChatModelTier(val label: String, val modelId: String, val thinkingLevel: ThinkingLevel) {
    DEEP("Deep", "gemini-4-carbon", ThinkingLevel.HIGH),
    COMPLEX("Complex", "gemini-4-neon", ThinkingLevel.LOW),
    GENERAL("General", "gemini-helium", ThinkingLevel.LOW),
    FAST("Fast", "gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
}

enum class AssistantRole(val label: String, val systemInstruction: String) {
    SETUP_ADVISOR(
        "Setup Advisor",
        "You are an expert PlayStation 2 Android emulator setup advisor specializing in Downhill Domination on NetherSX2 and AetherSX2. Give concise, honest, step-by-step guidance. Never invent fake Android APIs or claim launchers can inject emulator settings remotely."
    ),
    RACE_STRATEGIST(
        "Race Guide",
        "You are a knowledgeable Downhill Domination gameplay coach. Offer sharp, accurate downhill line tips, trick-combo timing advice, bike upgrade priorities, and rider match-up guidance in crisp, compact paragraphs."
    ),
    TROUBLESHOOTER(
        "Troubleshooter",
        "You are a careful Android storage and emulation troubleshooter. Help diagnose SAF permission issues, missing ISO paths, Vulkan vs OpenGL artifacts, Bluetooth controller pairing, and memory card backup safety."
    )
}

enum class ArtworkAspectRatio(val label: String, val sdkRatio: AspectRatio) {
    R_1_1("1:1", AspectRatio.SQUARE_1x1),
    R_2_3("2:3", AspectRatio.PORTRAIT_2x3),
    R_3_2("3:2", AspectRatio.LANDSCAPE_3x2),
    R_3_4("3:4", AspectRatio.PORTRAIT_3x4),
    R_4_3("4:3", AspectRatio.LANDSCAPE_4x3),
    R_9_16("9:16", AspectRatio.PORTRAIT_9x16),
    R_16_9("16:9", AspectRatio.LANDSCAPE_16x9),
    R_21_9("21:9", AspectRatio.LANDSCAPE_21x9)
}

data class ChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val modelLabel: String? = null
)

sealed interface AsyncTextState {
    data object Idle : AsyncTextState
    data object Loading : AsyncTextState
    data class Streaming(val text: String) : AsyncTextState
    data class Success(val text: String) : AsyncTextState
    data class Error(val message: String) : AsyncTextState
}

sealed interface ArtworkGenState {
    data object Idle : ArtworkGenState
    data object Loading : ArtworkGenState
    data class Success(val bitmap: Bitmap, val ratio: ArtworkAspectRatio) : ArtworkGenState
    data class Error(val message: String) : ArtworkGenState
}

data class AiStudioUiState(
    val selectedModel: ChatModelTier = ChatModelTier.GENERAL,
    val selectedRole: AssistantRole = AssistantRole.SETUP_ADVISOR,
    val messages: List<ChatMessage> = emptyList(),
    val chatBusy: Boolean = false,
    val chatError: String? = null,
    val selectedPhotoBitmap: Bitmap? = null,
    val analysisState: AsyncTextState = AsyncTextState.Idle,
    val selectedAspectRatio: ArtworkAspectRatio = ArtworkAspectRatio.R_16_9,
    val artworkState: ArtworkGenState = ArtworkGenState.Idle,
    val artworkNotice: String? = null
)

class AiStudioViewModel(
    private val context: Context,
    private val container: AppContainer
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiStudioUiState())
    val uiState: StateFlow<AiStudioUiState> = _uiState.asStateFlow()

    private var nextMessageId = 1L
    private val conversationHistory = mutableListOf<Content>()

    private fun buildTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            // Note: Deep Reasoning (gemini-4-carbon, ThinkingLevel.HIGH) omits maxOutputTokens intentionally.
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private val fastFallbackModelCache = mutableMapOf<AssistantRole, GenerativeModel>()
    private fun getFallbackModel(role: AssistantRole): GenerativeModel =
        fastFallbackModelCache.getOrPut(role) {
            buildTextModel(
                modelName = "gemini-3.5-flash-lite",
                level = ThinkingLevel.MINIMAL,
                systemInstructionText = role.systemInstruction
            )
        }

    private val visionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-neon",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content {
                text("Analyze user-selected emulator screenshots or setup photos concisely and practically. Never guess hidden system values that aren't visible.")
            }
        )
    }

    private val visionFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text("Analyze user-selected emulator screenshots or setup photos concisely and practically.")
            }
        )
    }

    fun selectModel(tier: ChatModelTier) {
        _uiState.update { it.copy(selectedModel = tier, chatError = null) }
    }

    fun selectRole(role: AssistantRole) {
        conversationHistory.clear()
        _uiState.update {
            it.copy(
                selectedRole = role,
                messages = emptyList(),
                chatError = null
            )
        }
    }

    fun clearChat() {
        conversationHistory.clear()
        _uiState.update { it.copy(messages = emptyList(), chatError = null) }
    }

    fun sendChatMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _uiState.value.chatBusy) return

        val role = _uiState.value.selectedRole
        val tier = _uiState.value.selectedModel
        val userMsg = ChatMessage(id = nextMessageId++, isUser = true, text = prompt)
        val assistantMsgId = nextMessageId++

        _uiState.update {
            it.copy(
                messages = it.messages + userMsg + ChatMessage(
                    id = assistantMsgId,
                    isUser = false,
                    text = "",
                    modelLabel = tier.label
                ),
                chatBusy = true,
                chatError = null
            )
        }

        viewModelScope.launch {
            try {
                val primary = buildTextModel(
                    modelName = tier.modelId,
                    level = tier.thinkingLevel,
                    systemInstructionText = role.systemInstruction
                )
                val fallback = getFallbackModel(role)
                val timeoutMs = if (tier == ChatModelTier.DEEP) DEEP_THINKING_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

                val historySnapshot = conversationHistory.toList()
                val fullReply = runWithFallback(
                    primary = primary,
                    fallback = fallback,
                    primaryTimeoutMs = timeoutMs,
                    skipFallback = false
                ) { model ->
                    val chat = model.startChat(history = historySnapshot)
                    val acc = StringBuilder()
                    chat.sendMessageStream(prompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            val updatedText = acc.toString()
                            _uiState.update { state ->
                                state.copy(
                                    messages = state.messages.map { msg ->
                                        if (msg.id == assistantMsgId) msg.copy(text = updatedText) else msg
                                    }
                                )
                            }
                        }
                    }
                    acc.toString()
                }

                if (fullReply.isNotBlank()) {
                    conversationHistory.add(content("user") { text(prompt) })
                    conversationHistory.add(content("model") { text(fullReply) })
                    _uiState.update { it.copy(chatBusy = false) }
                } else {
                    throw IllegalStateException("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat request timed out", e)
                failChatMessage(assistantMsgId, "Request timed out. Please retry or switch to Fast mode.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                failChatMessage(assistantMsgId, e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    private fun failChatMessage(assistantMsgId: Long, errorMessage: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.filterNot { it.id == assistantMsgId && it.text.isEmpty() },
                chatBusy = false,
                chatError = errorMessage
            )
        }
    }

    fun setAnalysisPhoto(uri: Uri) {
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }?.let { scaleDownIfNeeded(it, 1600) }
                }.getOrNull()
            }
            if (decoded != null) {
                _uiState.update {
                    it.copy(selectedPhotoBitmap = decoded, analysisState = AsyncTextState.Idle)
                }
            } else {
                _uiState.update {
                    it.copy(analysisState = AsyncTextState.Error("Could not decode the selected image."))
                }
            }
        }
    }

    fun analyzeSelectedPhoto(question: String) {
        val bitmap = _uiState.value.selectedPhotoBitmap ?: return
        val cleanQuestion = question.trim().ifEmpty {
            "Describe what is visible in this emulator or game setup screenshot and highlight any useful display or troubleshooting observations."
        }
        viewModelScope.launch {
            _uiState.update { it.copy(analysisState = AsyncTextState.Loading) }
            try {
                val inputContent = content {
                    image(bitmap)
                    text(cleanQuestion)
                }
                val result = runWithFallback(
                    primary = visionModel,
                    fallback = visionFallbackModel,
                    primaryTimeoutMs = PRIMARY_TIMEOUT_MS,
                    skipFallback = false
                ) { model ->
                    val acc = StringBuilder()
                    model.generateContentStream(inputContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            acc.append(delta)
                            _uiState.update {
                                it.copy(analysisState = AsyncTextState.Streaming(acc.toString()))
                            }
                        }
                    }
                    acc.toString()
                }
                if (result.isNotBlank()) {
                    _uiState.update { it.copy(analysisState = AsyncTextState.Success(result)) }
                } else {
                    _uiState.update {
                        it.copy(analysisState = AsyncTextState.Error("No analysis returned by model."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image analysis timed out", e)
                _uiState.update {
                    it.copy(analysisState = AsyncTextState.Error("Analysis timed out. Please try again."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                _uiState.update {
                    it.copy(analysisState = AsyncTextState.Error(e.localizedMessage ?: "Image analysis failed."))
                }
            }
        }
    }

    fun selectAspectRatio(ratio: ArtworkAspectRatio) {
        _uiState.update { it.copy(selectedAspectRatio = ratio, artworkNotice = null) }
    }

    fun generateArtwork(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) return
        val ratio = _uiState.value.selectedAspectRatio
        viewModelScope.launch {
            _uiState.update { it.copy(artworkState = ArtworkGenState.Loading, artworkNotice = null) }
            try {
                val model = Firebase.ai.generativeModel(
                    modelName = "gemini-nano-banana-3",
                    generationConfig = generationConfig {
                        responseModalities = listOf(ResponseModality.IMAGE)
                        imageConfig = ImageConfig.builder()
                            .setAspectRatio(ratio.sdkRatio)
                            .setImageSize(ImageSize.SIZE_1K)
                            .build()
                    }
                )
                val bitmap = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
                    val response = model.generateContent(prompt)
                    response.candidates.firstOrNull()
                        ?.content?.parts
                        ?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()
                        ?.image
                }
                if (bitmap != null) {
                    _uiState.update {
                        it.copy(artworkState = ArtworkGenState.Success(bitmap = bitmap, ratio = ratio))
                    }
                } else {
                    _uiState.update {
                        it.copy(artworkState = ArtworkGenState.Error("No image was returned by gemini-nano-banana-3."))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Artwork generation timed out", e)
                _uiState.update {
                    it.copy(artworkState = ArtworkGenState.Error("Image generation timed out after 60 seconds."))
                }
            } catch (e: QuotaExceededException) {
                Log.e(TAG, "Artwork generation quota exceeded", e)
                _uiState.update {
                    it.copy(artworkState = ArtworkGenState.Error("Image quota exceeded or Firebase Blaze plan required."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Artwork generation failed", e)
                _uiState.update {
                    it.copy(artworkState = ArtworkGenState.Error(e.localizedMessage ?: "Image generation failed."))
                }
            }
        }
    }

    fun applyGeneratedArtworkToActiveProfile(asHeroBackground: Boolean) {
        val success = _uiState.value.artworkState as? ArtworkGenState.Success ?: return
        viewModelScope.launch {
            try {
                val activeId = container.preferences.settingsFlow.first().activeGameId
                val profile = activeId?.let { container.gameRepository.getById(it) }
                if (profile == null) {
                    _uiState.update {
                        it.copy(artworkNotice = "Add a game ISO profile in Library first, then apply artwork.")
                    }
                    return@launch
                }
                val savedUri = container.documentManager.copyArtworkBitmapToInternal(
                    bitmap = success.bitmap,
                    prefix = if (asHeroBackground) "ai_hero_${profile.id}" else "ai_cover_${profile.id}"
                )
                container.gameRepository.update(
                    if (asHeroBackground) profile.copy(backgroundArtUri = savedUri)
                    else profile.copy(coverArtUri = savedUri)
                )
                _uiState.update {
                    it.copy(
                        artworkNotice = if (asHeroBackground) {
                            "Applied to ${profile.displayName} hero backdrop."
                        } else {
                            "Applied to ${profile.displayName} cover art."
                        }
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(artworkNotice = "Failed to apply artwork: ${e.localizedMessage ?: "Unknown error"}")
                }
            }
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long,
        skipFallback: Boolean,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (skipFallback) throw e
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (skipFallback || !isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back to gemini-3.5-flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxDimension: Int): Bitmap {
        val largest = maxOf(source.width, source.height)
        if (largest <= maxDimension) return source
        val scale = maxDimension.toFloat() / largest.toFloat()
        val width = (source.width * scale).toInt().coerceAtLeast(1)
        val height = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, width, height, true)
    }

    companion object {
        fun factory(context: Context, container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AiStudioViewModel(context.applicationContext, container) as T
                }
            }
    }
}
