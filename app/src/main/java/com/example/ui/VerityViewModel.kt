package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.VerityAiRepository
import com.example.model.AiGenerationState
import com.example.model.AssistantMode
import com.example.model.ChatMessage
import com.example.model.VerityMood
import com.example.model.VerityUiState
import com.example.voice.VoiceController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "VerityViewModel"

class VerityViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VerityAiRepository()

    private val _uiState = MutableStateFlow(VerityUiState())
    val uiState: StateFlow<VerityUiState> = _uiState.asStateFlow()

    private var activeJob: Job? = null
    private var lastFailedPrompt: String? = null

    private val voiceController = VoiceController(
        context = application,
        onPartialSpeech = { partial ->
            _uiState.update { it.copy(partialSpeechText = partial, voiceStatusMessage = null) }
        },
        onFinalSpeech = { spokenText ->
            _uiState.update { it.copy(partialSpeechText = "", isListening = false, voiceStatusMessage = null) }
            sendMessage(spokenText)
        },
        onListeningChanged = { listening ->
            _uiState.update { state ->
                state.copy(
                    isListening = listening,
                    partialSpeechText = if (!listening) "" else state.partialSpeechText
                )
            }
        },
        onVoiceError = { errorMsg ->
            _uiState.update { it.copy(isListening = false, partialSpeechText = "", voiceStatusMessage = errorMsg) }
        }
    )

    init {
        _uiState.update {
            it.copy(isVoiceAvailable = voiceController.isSpeechRecognitionAvailable())
        }
    }

    fun toggleSimpleAiMode() {
        voiceController.stopSpeaking()
        _uiState.update { state ->
            val nextMode = if (state.mode == AssistantMode.VERITY) {
                AssistantMode.SIMPLE_AI
            } else {
                AssistantMode.VERITY
            }
            state.copy(
                mode = nextMode,
                voiceStatusMessage = null,
                generationState = if (state.generationState is AiGenerationState.Error) {
                    AiGenerationState.Idle
                } else {
                    state.generationState
                }
            )
        }
    }

    fun toggleVoiceReply() {
        _uiState.update { state ->
            val next = !state.isVoiceReplyEnabled
            if (!next) voiceController.stopSpeaking()
            state.copy(isVoiceReplyEnabled = next)
        }
    }

    fun startVoiceListening() {
        _uiState.update { it.copy(voiceStatusMessage = null) }
        voiceController.startListening()
    }

    fun stopVoiceListening() {
        voiceController.stopListening()
    }

    fun onMicPermissionDenied() {
        _uiState.update {
            it.copy(voiceStatusMessage = "Please allow microphone permission so I can hear your voice.")
        }
    }

    fun dismissVoiceStatus() {
        _uiState.update { it.copy(voiceStatusMessage = null) }
    }

    fun resetConversation() {
        activeJob?.cancel()
        voiceController.stopSpeaking()
        lastFailedPrompt = null
        _uiState.update { state ->
            VerityUiState(
                mode = state.mode,
                isVoiceReplyEnabled = state.isVoiceReplyEnabled,
                isVoiceAvailable = state.isVoiceAvailable
            )
        }
    }

    fun retryLastMessage() {
        val prompt = lastFailedPrompt ?: return
        sendMessage(prompt, appendUserMessage = false)
    }

    fun sendMessage(rawText: String, appendUserMessage: Boolean = true) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return

        activeJob?.cancel()
        voiceController.stopSpeaking()
        lastFailedPrompt = null

        val snapshot = _uiState.value
        val historyBeforeSend = snapshot.messages

        if (appendUserMessage) {
            val userMsg = ChatMessage(
                id = UUID.randomUUID().toString(),
                text = trimmed,
                isUser = true,
                mode = snapshot.mode
            )
            _uiState.update {
                it.copy(
                    messages = it.messages + userMsg,
                    generationState = AiGenerationState.Thinking,
                    voiceStatusMessage = null
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    generationState = AiGenerationState.Thinking,
                    voiceStatusMessage = null
                )
            }
        }

        activeJob = viewModelScope.launch {
            val currentState = _uiState.value
            if (currentState.mode == AssistantMode.VERITY) {
                handleVerityTurn(trimmed, historyBeforeSend, currentState)
            } else {
                handleSimpleAiTurn(trimmed, historyBeforeSend)
            }
        }
    }

    private suspend fun handleVerityTurn(
        prompt: String,
        history: List<ChatMessage>,
        snapshot: VerityUiState
    ) {
        try {
            val result = repository.generateVerityReply(
                userMessage = prompt,
                history = history,
                currentMood = snapshot.mood,
                moodNumber = snapshot.moodNumber,
                verityTurnCount = snapshot.verityTurnCount,
                hasSnappedOnce = snapshot.hasSnappedOnce
            )

            val newMoodNumber = (snapshot.moodNumber + result.moodDelta).coerceIn(0, 100)
            val resolvedMood = when {
                newMoodNumber >= 80 && result.mood == VerityMood.FRIENDLY -> VerityMood.HAPPY
                newMoodNumber <= 25 -> VerityMood.ANGRY
                newMoodNumber <= 50 && result.mood == VerityMood.HAPPY -> VerityMood.ANNOYED
                else -> result.mood
            }

            val aiMsg = ChatMessage(
                id = UUID.randomUUID().toString(),
                text = result.reply,
                isUser = false,
                mode = AssistantMode.VERITY,
                moodAtTime = resolvedMood,
                moodDelta = result.moodDelta
            )

            _uiState.update { state ->
                state.copy(
                    mood = resolvedMood,
                    moodNumber = newMoodNumber,
                    lastMoodDelta = result.moodDelta,
                    verityTurnCount = state.verityTurnCount + 1,
                    hasSnappedOnce = state.hasSnappedOnce || result.suddenShiftTriggered,
                    messages = state.messages + aiMsg,
                    generationState = AiGenerationState.Idle
                )
            }

            if (_uiState.value.isVoiceReplyEnabled) {
                voiceController.speak(result.reply, AssistantMode.VERITY, resolvedMood)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Verity response timed out", e)
            lastFailedPrompt = prompt
            _uiState.update {
                it.copy(generationState = AiGenerationState.Error("Response timed out after 60s. Please retry."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Verity AI error", e)
            lastFailedPrompt = prompt
            _uiState.update {
                it.copy(
                    generationState = AiGenerationState.Error(
                        e.localizedMessage ?: "Could not reach Verity AI."
                    )
                )
            }
        }
    }

    private suspend fun handleSimpleAiTurn(
        prompt: String,
        history: List<ChatMessage>
    ) {
        var latestText = ""
        try {
            repository.streamSimpleAiReply(
                userMessage = prompt,
                history = history
            ).collect { partial ->
                latestText = partial
                _uiState.update {
                    it.copy(generationState = AiGenerationState.Streaming(partial))
                }
            }

            val aiMsg = ChatMessage(
                id = UUID.randomUUID().toString(),
                text = latestText,
                isUser = false,
                mode = AssistantMode.SIMPLE_AI
            )

            _uiState.update { state ->
                state.copy(
                    messages = state.messages + aiMsg,
                    generationState = AiGenerationState.Idle
                )
            }

            if (_uiState.value.isVoiceReplyEnabled) {
                voiceController.speak(latestText, AssistantMode.SIMPLE_AI, VerityMood.FRIENDLY)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Simple AI streaming timed out", e)
            lastFailedPrompt = prompt
            _uiState.update {
                it.copy(generationState = AiGenerationState.Error("Simple AI timed out after 60s. Please retry."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Simple AI error", e)
            lastFailedPrompt = prompt
            _uiState.update {
                it.copy(
                    generationState = AiGenerationState.Error(
                        e.localizedMessage ?: "Simple AI request failed."
                    )
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
    }
}
