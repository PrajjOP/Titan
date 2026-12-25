package com.example.ui.tutor

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Subject
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "AiTutorViewModel"
private const val LIVE_MODEL_NAME = "gemini-4-live"
private const val PRIMARY_TEXT_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_TEXT_MODEL = "gemini-3.5-flash-lite"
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

enum class LiveVoiceState {
    IDLE,
    CONNECTING,
    LIVE,
    ERROR
}

data class ChatEntry(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val subjectLabel: String = ""
)

sealed interface DoubtSolverUiState {
    data object Idle : DoubtSolverUiState
    data object Loading : DoubtSolverUiState
    data class Streaming(val text: String) : DoubtSolverUiState
    data class Success(val text: String) : DoubtSolverUiState
    data class Error(val message: String) : DoubtSolverUiState
}

@OptIn(PublicPreviewAPI::class)
class AiTutorViewModel : ViewModel() {

    private val _liveState = MutableStateFlow(LiveVoiceState.IDLE)
    val liveState: StateFlow<LiveVoiceState> = _liveState.asStateFlow()

    private val _liveError = MutableStateFlow<String?>(null)
    val liveError: StateFlow<String?> = _liveError.asStateFlow()

    private val _selectedSubject = MutableStateFlow(Subject.GENERAL)
    val selectedSubject: StateFlow<Subject> = _selectedSubject.asStateFlow()

    private val _selectedVoice = MutableStateFlow("Puck")
    val selectedVoice: StateFlow<String> = _selectedVoice.asStateFlow()

    private val _liveLog = MutableStateFlow<List<ChatEntry>>(emptyList())
    val liveLog: StateFlow<List<ChatEntry>> = _liveLog.asStateFlow()

    private val _solverState = MutableStateFlow<DoubtSolverUiState>(DoubtSolverUiState.Idle)
    val solverState: StateFlow<DoubtSolverUiState> = _solverState.asStateFlow()

    private var activeSession: LiveSession? = null
    private var entrySeq = 1L

    private fun buildSystemPrompt(subject: Subject): String {
        val domain = when (subject) {
            Subject.MATHS -> "IIT-JEE Mathematics (Calculus, Algebra, Coordinate Geometry, Vectors, Trigonometry)"
            Subject.PHYSICS -> "IIT-JEE Physics (Mechanics, Electromagnetism, Optics, Thermodynamics, Modern Physics)"
            Subject.CHEMISTRY -> "IIT-JEE Chemistry (Organic Mechanisms, Inorganic Trends, Physical Numericals)"
            Subject.GENERAL -> "IIT-JEE Main & Advanced (Mathematics, Physics, and Chemistry)"
        }
        return "You are an expert, friendly, concise tutor for $domain. Explain concepts clearly, point out common JEE traps, give step-by-step intuition, and encourage active problem solving. Keep spoken replies focused and easy to follow."
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(buildSystemPrompt(_selectedSubject.value))
            }
        )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = createTextModel(PRIMARY_TEXT_MODEL, ThinkingLevel.LOW)
        val fallback = createTextModel(FALLBACK_TEXT_MODEL, ThinkingLevel.MINIMAL)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun setSubject(subject: Subject) {
        _selectedSubject.value = subject
    }

    fun setVoice(voiceName: String) {
        _selectedVoice.value = voiceName
    }

    fun appendContextMessage(text: String) {
        if (text.isBlank()) return
        _liveLog.value = _liveLog.value + ChatEntry(
            id = entrySeq++,
            fromUser = true,
            text = text,
            subjectLabel = _selectedSubject.value.label
        )
    }

    /**
     * Starts a real-time bidirectional voice conversation using Gemini Live API (gemini-4-live)
     * through Firebase AI Logic. Caller must have RECORD_AUDIO permission granted.
     */
    @SuppressLint("MissingPermission")
    fun startLiveConversation(initialContextPrompt: String = "") {
        if (_liveState.value == LiveVoiceState.CONNECTING || _liveState.value == LiveVoiceState.LIVE) {
            return
        }
        viewModelScope.launch {
            _liveError.value = null
            _liveState.value = LiveVoiceState.CONNECTING
            try {
                val subject = _selectedSubject.value
                val liveModel = Firebase.ai.liveModel(
                    modelName = LIVE_MODEL_NAME,
                    generationConfig = liveGenerationConfig {
                        responseModality = ResponseModality.AUDIO
                        speechConfig = SpeechConfig(voice = Voice(_selectedVoice.value))
                    },
                    systemInstruction = content {
                        text(buildSystemPrompt(subject))
                    }
                )
                val session = liveModel.connect()
                activeSession = session

                // Start real-time microphone capture & speaker output handled by Firebase AI Logic Live API
                session.startAudioConversation()
                _liveState.value = LiveVoiceState.LIVE
                _liveLog.value = _liveLog.value + ChatEntry(
                    id = entrySeq++,
                    fromUser = false,
                    text = "Connected to Gemini Live (${subject.label} · ${_selectedVoice.value}). Start speaking your question!",
                    subjectLabel = subject.label
                )

                if (initialContextPrompt.isNotBlank()) {
                    appendContextMessage(initialContextPrompt)
                    try {
                        session.send(initialContextPrompt)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Optional initial context send skipped: ${e.message}")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini Live voice session failed", e)
                cleanupSession()
                _liveError.value = e.localizedMessage
                    ?: "Could not start live voice session. Please check connection and try again."
                _liveState.value = LiveVoiceState.ERROR
            }
        }
    }

    fun sendLiveTextHint(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        val session = activeSession ?: return
        viewModelScope.launch {
            try {
                appendContextMessage(clean)
                session.send(clean)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send prompt to live session", e)
                _liveError.value = e.localizedMessage ?: "Failed to send message."
            }
        }
    }

    fun stopLiveConversation() {
        viewModelScope.launch {
            cleanupSession()
            _liveState.value = LiveVoiceState.IDLE
        }
    }

    private suspend fun cleanupSession() {
        val session = activeSession
        activeSession = null
        if (session != null) {
            try {
                session.stopAudioConversation()
            } catch (e: Exception) {
                Log.w(TAG, "stopAudioConversation warning: ${e.message}")
            }
            try {
                session.close()
            } catch (e: Exception) {
                Log.w(TAG, "session.close warning: ${e.message}")
            }
        }
    }

    /**
     * Text / Photo doubt solver with streaming output and split-timeout failover
     * (gemini-4-hydrogen LOW -> gemini-3.5-flash-lite MINIMAL).
     */
    fun solveDoubtStream(promptText: String, image: Bitmap? = null) {
        val clean = promptText.trim()
        if (clean.isEmpty() && image == null) return
        viewModelScope.launch {
            _solverState.value = DoubtSolverUiState.Loading
            try {
                val requestContent = content {
                    if (image != null) {
                        image(image)
                    }
                    text(
                        clean.ifEmpty {
                            "Solve this JEE ${_selectedSubject.value.label} question step by step and highlight the key concept."
                        }
                    )
                }
                val finalAnswer = runWithFallback { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(requestContent).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _solverState.value = DoubtSolverUiState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }
                if (finalAnswer.isNotBlank()) {
                    _solverState.value = DoubtSolverUiState.Success(finalAnswer)
                } else {
                    _solverState.value = DoubtSolverUiState.Error("The AI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Doubt solver timed out", e)
                _solverState.value = DoubtSolverUiState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Doubt solver failed", e)
                _solverState.value = DoubtSolverUiState.Error(
                    e.localizedMessage ?: "Failed to solve doubt. Please try again."
                )
            }
        }
    }

    fun clearSolver() {
        _solverState.value = DoubtSolverUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        val session = activeSession
        activeSession = null
        if (session != null) {
            try {
                session.stopAudioConversation()
            } catch (_: Exception) {}
        }
    }
}
