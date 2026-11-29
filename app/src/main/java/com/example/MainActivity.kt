package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.VerityScreen
import com.example.ui.VerityViewModel
import com.example.ui.theme.VerityTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            VerityTheme {
                val viewModel: VerityViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                VerityScreen(
                    uiState = uiState,
                    onSendMessage = viewModel::sendMessage,
                    onToggleSimpleAi = viewModel::toggleSimpleAiMode,
                    onToggleVoiceReply = viewModel::toggleVoiceReply,
                    onStartListening = viewModel::startVoiceListening,
                    onStopListening = viewModel::stopVoiceListening,
                    onMicPermissionDenied = viewModel::onMicPermissionDenied,
                    onDismissVoiceStatus = viewModel::dismissVoiceStatus,
                    onResetChat = viewModel::resetConversation,
                    onRetryLast = viewModel::retryLastMessage
                )
            }
        }
    }
}
