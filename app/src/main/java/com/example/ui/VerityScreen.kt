package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AiGenerationState
import com.example.model.AssistantMode
import com.example.model.ChatMessage
import com.example.model.VerityMood
import com.example.model.VerityUiState
import com.example.ui.components.VerityFaceAvatar
import com.example.ui.components.moodAccentColor
import com.example.ui.theme.MoodAngryCrimson
import com.example.ui.theme.MoodHappyEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.SimpleAiIndigo
import com.example.ui.theme.SimpleAiTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VerityScreen(
    uiState: VerityUiState,
    onSendMessage: (String) -> Unit,
    onToggleSimpleAi: () -> Unit,
    onToggleVoiceReply: () -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onDismissVoiceStatus: () -> Unit,
    onResetChat: () -> Unit,
    onRetryLast: () -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val isThinking = uiState.generationState is AiGenerationState.Thinking
    val streamingText = (uiState.generationState as? AiGenerationState.Streaming)?.partialText
    val accentColor by animateColorAsState(
        targetValue = moodAccentColor(uiState.mode, uiState.mood),
        animationSpec = tween(300),
        label = "screenAccent"
    )

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onStartListening()
        } else {
            onMicPermissionDenied()
        }
    }

    fun handleMicClick() {
        if (uiState.isListening) {
            onStopListening()
            return
        }
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            onStartListening()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(uiState.messages.size, streamingText, uiState.generationState) {
        val totalItems = uiState.messages.size +
            (if (isThinking || streamingText != null || uiState.generationState is AiGenerationState.Error) 1 else 0)
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            VerityTopBar(
                mode = uiState.mode,
                isVoiceReplyEnabled = uiState.isVoiceReplyEnabled,
                onToggleSimpleAi = onToggleSimpleAi,
                onToggleVoiceReply = onToggleVoiceReply,
                onResetChat = onResetChat
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                // Compact Verity Mood & Number Card OR Simple AI Status Strip
                MoodStatusBanner(
                    uiState = uiState,
                    accentColor = accentColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )

                // Conversation List
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (uiState.messages.isEmpty() && !isThinking && streamingText == null) {
                        item {
                            EmptyConversationState(
                                mode = uiState.mode,
                                mood = uiState.mood,
                                isListening = uiState.isListening,
                                onStarterClick = { prompt -> onSendMessage(prompt) }
                            )
                        }
                    }

                    items(uiState.messages, key = { it.id }) { message ->
                        ChatBubble(message = message)
                    }

                    if (isThinking) {
                        item {
                            ThinkingBubble(
                                mode = uiState.mode,
                                accentColor = accentColor
                            )
                        }
                    }

                    if (!streamingText.isNullOrBlank()) {
                        item {
                            ChatBubble(
                                message = ChatMessage(
                                    id = "streaming",
                                    text = streamingText,
                                    isUser = false,
                                    mode = uiState.mode
                                )
                            )
                        }
                    }

                    if (uiState.generationState is AiGenerationState.Error) {
                        item {
                            ErrorRetryBanner(
                                message = uiState.generationState.message,
                                onRetry = onRetryLast
                            )
                        }
                    }
                }

                // Live Listening Indicator
                AnimatedVisibility(
                    visible = uiState.isListening,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    ListeningBanner(
                        partialText = uiState.partialSpeechText,
                        accentColor = accentColor,
                        onStop = onStopListening
                    )
                }

                // Voice status/permission message
                AnimatedVisibility(
                    visible = uiState.voiceStatusMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    uiState.voiceStatusMessage?.let { statusMsg ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            color = ObsidianCard,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ObsidianOutline)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = statusMsg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissVoiceStatus,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Dismiss message",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Input + Mic Bar
                InputBar(
                    text = inputText,
                    onTextChange = { inputText = it },
                    mode = uiState.mode,
                    isListening = uiState.isListening,
                    isSending = isThinking || streamingText != null,
                    accentColor = accentColor,
                    onMicClick = ::handleMicClick,
                    onSendClick = {
                        if (inputText.isNotBlank()) {
                            val toSend = inputText
                            inputText = ""
                            onSendMessage(toSend)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun VerityTopBar(
    mode: AssistantMode,
    isVoiceReplyEnabled: Boolean,
    onToggleSimpleAi: () -> Unit,
    onToggleVoiceReply: () -> Unit,
    onResetChat: () -> Unit
) {
    val isSimple = mode == AssistantMode.SIMPLE_AI
    Surface(
        color = ObsidianBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isSimple) "Professional Assistant" else "Minecraft Verity Entity",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSimple) SimpleAiTeal else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Dedicated "Simple AI" Option Pill
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (isSimple) SimpleAiIndigo else ObsidianCard,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSimple) SimpleAiTeal else ObsidianOutline
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(onClick = onToggleSimpleAi)
                    .testTag("simple_ai_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isSimple) Icons.Default.AutoAwesome else Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = if (isSimple) Color.White else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.mode_simple_ai),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSimple) Color.White else TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(
                onClick = onToggleVoiceReply,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("tts_toggle_button")
            ) {
                Icon(
                    imageVector = if (isVoiceReplyEnabled) {
                        Icons.AutoMirrored.Filled.VolumeUp
                    } else {
                        Icons.AutoMirrored.Filled.VolumeOff
                    },
                    contentDescription = stringResource(R.string.cd_tts_toggle),
                    tint = if (isVoiceReplyEnabled) TextPrimary else TextSecondary
                )
            }

            IconButton(
                onClick = onResetChat,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("reset_chat_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = stringResource(R.string.cd_reset_chat),
                    tint = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun MoodStatusBanner(
    uiState: VerityUiState,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val animatedMoodNum by animateIntAsState(
        targetValue = uiState.moodNumber,
        animationSpec = tween(450),
        label = "moodNumberAnim"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = uiState.moodNumber / 100f,
        animationSpec = tween(450),
        label = "moodProgressAnim"
    )

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VerityFaceAvatar(
                mode = uiState.mode,
                mood = uiState.mood,
                isThinking = uiState.generationState is AiGenerationState.Thinking,
                isListening = uiState.isListening,
                size = 52.dp,
                contentDesc = stringResource(R.string.cd_verity_avatar)
            )

            Spacer(modifier = Modifier.width(14.dp))

            if (uiState.mode == AssistantMode.SIMPLE_AI) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.mood_professional),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.simple_ai_banner_note),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SimpleAiTeal
                    )
                }
            } else {
                val moodLabel = when (uiState.mood) {
                    VerityMood.HAPPY -> stringResource(R.string.mood_happy)
                    VerityMood.FRIENDLY -> stringResource(R.string.mood_friendly)
                    VerityMood.ANNOYED -> stringResource(R.string.mood_annoyed)
                    VerityMood.ANGRY -> stringResource(R.string.mood_angry)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = moodLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = accentColor
                            )
                            uiState.lastMoodDelta?.let { delta ->
                                if (delta != 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val deltaColor = if (delta > 0) MoodHappyEmerald else MoodAngryCrimson
                                    Surface(
                                        color = deltaColor.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = if (delta > 0) "+$delta" else "$delta",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = deltaColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = "${stringResource(R.string.mood_number_label)}: $animatedMoodNum/100",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            modifier = Modifier.testTag("mood_number_text")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = accentColor,
                        trackColor = ObsidianElevated
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyConversationState(
    mode: AssistantMode,
    mood: VerityMood,
    isListening: Boolean,
    onStarterClick: (String) -> Unit
) {
    val starters = if (mode == AssistantMode.SIMPLE_AI) {
        listOf(
            "Explain quantum computing simply",
            "Give me 5 productivity tips",
            "Write a short polite email"
        )
    } else {
        listOf(
            "Hey Verity! How are you doing?",
            "Tell me a cool fact about space",
            "How are you so smart?"
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VerityFaceAvatar(
            mode = mode,
            mood = mood,
            isThinking = false,
            isListening = isListening,
            size = 84.dp
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (mode == AssistantMode.SIMPLE_AI) {
                "Simple AI Ready"
            } else {
                "Hi! I'm Verity"
            },
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (mode == AssistantMode.SIMPLE_AI) {
                "Ask anything — get calm, accurate, professional answers by voice or text."
            } else {
                "Ask good questions and I'll stay happy — ask bad ones and I'll get angry! Tap the mic or type below."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(20.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            starters.forEach { prompt ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onStarterClick(prompt) }
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.isUser
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bubbleAccent = when {
        isUser -> ObsidianOutline
        message.mode == AssistantMode.SIMPLE_AI -> SimpleAiIndigo.copy(alpha = 0.55f)
        message.moodAtTime != null -> moodAccentColor(AssistantMode.VERITY, message.moodAtTime).copy(alpha = 0.50f)
        else -> ObsidianOutline
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = if (isUser) ObsidianElevated else ObsidianCard,
            border = BorderStroke(1.dp, bubbleAccent),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )

                if (!isUser && message.mode == AssistantMode.VERITY && message.moodDelta != null && message.moodDelta != 0) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val delta = message.moodDelta
                    val deltaColor = if (delta > 0) MoodHappyEmerald else MoodAngryCrimson
                    Text(
                        text = if (delta > 0) "Mood +$delta" else "Mood $delta",
                        style = MaterialTheme.typography.labelSmall,
                        color = deltaColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun ThinkingBubble(mode: AssistantMode, accentColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = accentColor
                )
                Text(
                    text = if (mode == AssistantMode.SIMPLE_AI) "Thinking..." else "Verity is thinking...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ErrorRetryBanner(
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MoodAngryCrimson.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, MoodAngryCrimson.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = MoodAngryCrimson),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("retry_button")
            ) {
                Text("Retry", color = Color.White)
            }
        }
    }
}

@Composable
private fun ListeningBanner(
    partialText: String,
    accentColor: Color,
    onStop: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = partialText.ifBlank { stringResource(R.string.listening_label) },
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(
                onClick = onStop,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = "Stop listening",
                    tint = accentColor
                )
            }
        }
    }
}

@Composable
private fun InputBar(
    text: String,
    onTextChange: (String) -> Unit,
    mode: AssistantMode,
    isListening: Boolean,
    isSending: Boolean,
    accentColor: Color,
    onMicClick: () -> Unit,
    onSendClick: () -> Unit
) {
    val placeholder = if (mode == AssistantMode.SIMPLE_AI) {
        stringResource(R.string.input_placeholder_simple)
    } else {
        stringResource(R.string.input_placeholder_verity)
    }

    Surface(
        color = ObsidianBg,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("message_input"),
                placeholder = {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSendClick() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianCard,
                    unfocusedContainerColor = ObsidianCard,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = ObsidianOutline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = accentColor
                )
            )

            // Voice Mic Button
            Surface(
                shape = CircleShape,
                color = if (isListening) MoodAngryCrimson else accentColor.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, if (isListening) MoodAngryCrimson else accentColor),
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMicClick)
                    .testTag("mic_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = stringResource(R.string.cd_mic_button),
                        tint = if (isListening) Color.White else accentColor
                    )
                }
            }

            // Send Button
            val canSend = text.isNotBlank() && !isSending
            Surface(
                shape = CircleShape,
                color = if (canSend) accentColor else ObsidianElevated,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(enabled = canSend, onClick = onSendClick)
                    .testTag("send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.cd_send_button),
                        tint = if (canSend) ObsidianBg else TextSecondary
                    )
                }
            }
        }
    }
}
