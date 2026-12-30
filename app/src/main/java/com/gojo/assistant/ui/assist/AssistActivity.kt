package com.gojo.assistant.ui.assist

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gojo.assistant.MainActivity
import com.gojo.assistant.domain.model.ResourceProfile
import com.gojo.assistant.ui.GojoViewModel
import com.gojo.assistant.ui.theme.GojoTheme

/**
 * Compact, mobile-native summon sheet launched only on user summon (Assistant role, Quick Settings
 * tile, or Home shortcut). Never stays attached to screen; tapping outside or Close returns
 * cleanly to the previous app.
 */
class AssistActivity : ComponentActivity() {

    private val viewModel: GojoViewModel by viewModels()

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.refreshEnvironment()
        if (granted) {
            viewModel.startVoiceCapture()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val autoHollowPurple = intent?.action == ACTION_HOLLOW_PURPLE
        if (autoHollowPurple) {
            viewModel.activateHollowPurpleDirectly()
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val messages by viewModel.messages.collectAsStateWithLifecycle()
            val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()

            LaunchedEffect(intent?.action) {
                if (intent?.action == Intent.ACTION_VOICE_COMMAND && uiState.deviceSnapshot?.hasMicPermission == true) {
                    viewModel.startVoiceCapture()
                }
            }

            GojoTheme(
                themePreference = uiState.themePreference,
                isHollowPurpleActive = uiState.activeProfile == ResourceProfile.HOLLOW_PURPLE,
            ) {
                CompactAssistSheet(
                    latestReply = messages.lastOrNull { it.role == "assistant" }?.content.orEmpty(),
                    activeProfile = uiState.activeProfile,
                    isListening = voiceState.isListening,
                    isSpeaking = voiceState.isSpeaking,
                    partialTranscript = voiceState.partialTranscript,
                    onMicClick = {
                        if (uiState.deviceSnapshot?.hasMicPermission == true) {
                            viewModel.startVoiceCapture()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    onStopAudio = { viewModel.stopVoiceAndSpeech() },
                    onSend = { viewModel.submitUserInput(it, fromVoice = false) },
                    onToggleHollowPurple = {
                        if (uiState.activeProfile == ResourceProfile.HOLLOW_PURPLE) {
                            viewModel.exitHollowPurpleDirectly()
                        } else {
                            viewModel.activateHollowPurpleDirectly()
                        }
                    },
                    onOpenFullApp = {
                        viewModel.stopVoiceAndSpeech()
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    },
                    onDismiss = {
                        viewModel.stopVoiceAndSpeech()
                        finish()
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        viewModel.stopVoiceAndSpeech()
        super.onDestroy()
    }

    companion object {
        const val ACTION_SUMMON = "com.gojo.assistant.ACTION_SUMMON"
        const val ACTION_HOLLOW_PURPLE = "com.gojo.assistant.ACTION_HOLLOW_PURPLE"
    }
}

@Composable
private fun CompactAssistSheet(
    latestReply: String,
    activeProfile: ResourceProfile,
    isListening: Boolean,
    isSpeaking: Boolean,
    partialTranscript: String,
    onMicClick: () -> Unit,
    onStopAudio: () -> Unit,
    onSend: (String) -> Unit,
    onToggleHollowPurple: () -> Unit,
    onOpenFullApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            tonalElevation = 6.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "GOJO • ${activeProfile.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (isListening) {
                                partialTranscript.ifBlank { "Listening…" }
                            } else {
                                "Compact assistant session"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row {
                        IconButton(onClick = onOpenFullApp) {
                            Icon(Icons.Rounded.OpenInFull, contentDescription = "Open full GOJO app")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Dismiss GOJO")
                        }
                    }
                }

                if (latestReply.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = latestReply,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                            maxLines = 6,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onToggleHollowPurple,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (activeProfile == ResourceProfile.HOLLOW_PURPLE) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                        ),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.padding(3.dp))
                        Text(if (activeProfile == ResourceProfile.HOLLOW_PURPLE) "Exit Hollow Purple" else "Hollow Purple")
                    }
                    if (isListening || isSpeaking) {
                        OutlinedButton(onClick = onStopAudio) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.padding(3.dp))
                            Text("Stop")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledIconButton(
                        onClick = if (isListening) onStopAudio else onMicClick,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isListening) "Stop listening" else "Speak",
                        )
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Ask GOJO…") },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (text.isNotBlank()) {
                                    onSend(text)
                                    text = ""
                                }
                            },
                        ),
                    )
                    FilledIconButton(
                        onClick = {
                            if (text.isNotBlank()) {
                                onSend(text)
                                text = ""
                            }
                        },
                        enabled = text.isNotBlank(),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}
