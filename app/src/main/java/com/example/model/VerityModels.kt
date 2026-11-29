package com.example.model

enum class AssistantMode {
    VERITY,
    SIMPLE_AI
}

enum class VerityMood {
    HAPPY,
    FRIENDLY,
    ANNOYED,
    ANGRY
}

data class ChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val mode: AssistantMode,
    val moodAtTime: VerityMood? = null,
    val moodDelta: Int? = null,
    val isError: Boolean = false
)

sealed interface AiGenerationState {
    data object Idle : AiGenerationState
    data object Thinking : AiGenerationState
    data class Streaming(val partialText: String) : AiGenerationState
    data class Error(val message: String) : AiGenerationState
}

data class VerityUiState(
    val mode: AssistantMode = AssistantMode.VERITY,
    val mood: VerityMood = VerityMood.FRIENDLY,
    val moodNumber: Int = 80,
    val lastMoodDelta: Int? = null,
    val verityTurnCount: Int = 0,
    val hasSnappedOnce: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val generationState: AiGenerationState = AiGenerationState.Idle,
    val isListening: Boolean = false,
    val partialSpeechText: String = "",
    val isVoiceReplyEnabled: Boolean = true,
    val isVoiceAvailable: Boolean = true,
    val voiceStatusMessage: String? = null
)
