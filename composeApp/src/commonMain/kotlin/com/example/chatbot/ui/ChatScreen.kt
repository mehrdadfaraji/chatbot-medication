package com.example.chatbot.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chatbot.data.AiBackend
import com.example.chatbot.data.UserBackendPreference
import com.example.chatbot.domain.Message
import com.example.chatbot.domain.ModelLoadState
import com.example.chatbot.domain.Role

private val UserBubbleColor = Color(0xFF008080)
private val UserBubbleTextColor = Color.White
private val AssistantBubbleColor = Color(0xFFE5E5EA)
private val AssistantBubbleTextColor = Color(0xFF1C1C1E)

// Chip palette. "Online" borrows the user-bubble teal so the signal
// "we're on the happy cloud path" is visually consistent with other
// positive affordances. "Offline" uses amber — warm, not scary; it's
// a normal state on airplane mode, not an error.
private val OnlineChipColor = Color(0xFFDCEEEC)
private val OnlineChipContent = Color(0xFF00504F)
private val OfflineChipColor = Color(0xFFFFF3D6)
private val OfflineChipContent = Color(0xFF7A4F00)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = viewModel { ChatViewModel() },
) {
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val modelLoadState by viewModel.modelLoadState.collectAsStateWithLifecycle()
    val activeBackend by viewModel.activeBackend.collectAsStateWithLifecycle()
    val backendPreference by viewModel.backendPreference.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val isModelLoading = modelLoadState is ModelLoadState.Loading
    val isStreaming = state is ChatUiState.Loading || state is ChatUiState.Streaming
    // Hide the dot indicator while the model warms up — the dedicated
    // ModelLoadingBanner at the top already owns that signal, and
    // showing both at once looks redundant.
    val showTypingIndicator = state is ChatUiState.Loading && !isModelLoading
    // Re-key on the length of the last message's content so the list scrolls
    // as tokens append to the live assistant bubble, not just on new items.
    val lastContentLength = messages.lastOrNull()?.content?.length ?: 0

    LaunchedEffect(messages.size, lastContentLength, showTypingIndicator) {
        val lastIdx = messages.size - 1 + if (showTypingIndicator) 1 else 0
        if (lastIdx >= 0) {
            listState.animateScrollToItem(lastIdx)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Chatbot", fontWeight = FontWeight.SemiBold) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
        ) {
            BackendSelector(
                preference = backendPreference,
                onSelect = viewModel::setBackendPreference,
            )

            BackendStatusChip(activeBackend)

            ModelStatusBanner(modelLoadState)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (messages.isEmpty() && !showTypingIndicator) {
                    EmptyState()
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(messages, key = { it.id }) { message ->
                            MessageBubble(message)
                        }
                        if (showTypingIndicator) {
                            item(key = "typing-indicator") {
                                TypingIndicator()
                            }
                        }
                    }
                }
            }

            (state as? ChatUiState.Error)?.let { error ->
                ErrorBanner(error.message)
            }

            Composer(
                value = input,
                onValueChange = { input = it },
                canSend = !isStreaming && !isModelLoading,
                onSend = {
                    viewModel.sendMessage(input)
                    input = ""
                },
            )
        }
    }
}

/**
 * 3-way segmented control letting the user override routing:
 *
 *  - **Auto**: follow [com.example.chatbot.data.connectivity.ConnectivityObserver].
 *    This is the original Lesson 6 behaviour.
 *  - **Online**: force the cloud backend even on airplane mode (user
 *    will see a network error — that's their choice, and the banner
 *    already surfaces it).
 *  - **On-device**: force Gemma even when Wi-Fi is up. Great for the
 *    demo, because you can show on-device generation without
 *    physically killing the host network.
 *
 * We keep the [BackendStatusChip] below this row unchanged — it
 * shows the _resolved_ backend (what will actually be called) as a
 * secondary confirmation. So if the user forces Offline, the chip
 * flips to amber "Offline · On-device" even though Wi-Fi is on —
 * which is exactly the signal we want.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackendSelector(
    preference: UserBackendPreference,
    onSelect: (UserBackendPreference) -> Unit,
) {
    // Ordered left-to-right in the control. Auto sits in the middle
    // so both forced options are one tap away from default.
    val options = listOf(
        UserBackendPreference.Online to "Online",
        UserBackendPreference.Auto to "Auto",
        UserBackendPreference.Offline to "On-device",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        SingleChoiceSegmentedButtonRow {
            options.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = preference == value,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = options.size,
                    ),
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/**
 * Small chip under the app bar showing which backend the next turn
 * will hit. Drives two animations:
 *
 *  - [Crossfade] between the "Online · …" and "Offline · …" text so
 *    switching isn't a harsh snap. A 200 ms fade is long enough to
 *    be visible, short enough to feel instant.
 *  - [animateColorAsState] on container + content colours. The colour
 *    animates _under_ the crossfade so a mid-transition frame blends
 *    cleanly instead of flashing the wrong palette.
 *
 * Kept intentionally decoupled from connectivity details: the chip
 * only knows [AiBackend]. That means if we later add a third backend
 * ("Online · Claude") the only change is here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackendStatusChip(backend: AiBackend) {
    val online = backend is AiBackend.Online
    val container by animateColorAsState(
        targetValue = if (online) OnlineChipColor else OfflineChipColor,
        animationSpec = tween(durationMillis = 220),
        label = "chip-container",
    )
    val content by animateColorAsState(
        targetValue = if (online) OnlineChipContent else OfflineChipContent,
        animationSpec = tween(durationMillis = 220),
        label = "chip-content",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssistChip(
            onClick = { /* no-op: informational only */ },
            label = {
                Crossfade(
                    targetState = backend,
                    animationSpec = tween(durationMillis = 200),
                    label = "chip-label",
                ) { current ->
                    val prefix = if (current is AiBackend.Online) "Online" else "Offline"
                    Text(
                        text = "$prefix · ${current.label}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            },
            colors = AssistChipDefaults.assistChipColors(
                containerColor = container,
                labelColor = content,
            ),
            border = null,
        )
    }
}

@Composable
private fun ModelStatusBanner(state: ModelLoadState) {
    when (state) {
        // Ready and NotLoaded render nothing — the chat transcript tells
        // the whole story. We intentionally also hide the banner while
        // the model is "NotLoaded" because that just means the user
        // hasn't sent anything yet; no need to alarm them.
        ModelLoadState.Ready, ModelLoadState.NotLoaded -> Unit

        ModelLoadState.Loading -> Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Loading Gemma 2B…",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "Warming up the on-device model. First turn only — subsequent replies are instant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                }
            }
        }

        is ModelLoadState.Failed -> Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "On-device model unavailable",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(message: Message) {
    val isUser = message.role == Role.User
    val bubbleColor = if (isUser) UserBubbleColor else AssistantBubbleColor
    val textColor = if (isUser) UserBubbleTextColor else AssistantBubbleTextColor

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = bubbleColor,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp,
            ),
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            Text(
                text = message.content,
                color = textColor,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun TypingIndicator() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
    ) {
        Surface(
            color = AssistantBubbleColor,
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = 4.dp,
                bottomEnd = 16.dp,
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TypingDot(delayMillis = 0)
                TypingDot(delayMillis = 150)
                TypingDot(delayMillis = 300)
            }
        }
    }
}

@Composable
private fun TypingDot(delayMillis: Int) {
    val transition = rememberInfiniteTransition(label = "typing")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, delayMillis = delayMillis),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "typing-dot-alpha",
    )
    Box(
        modifier = Modifier
            .size(8.dp)
            .background(
                color = AssistantBubbleTextColor.copy(alpha = alpha),
                shape = CircleShape,
            ),
    )
}

@Composable
private fun ErrorBanner(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    canSend: Boolean,
    onSend: () -> Unit,
) {
    Surface(
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Type a message…") },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = { if (canSend && value.isNotBlank()) onSend() },
                ),
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = onSend,
                enabled = canSend && value.isNotBlank(),
                shape = RoundedCornerShape(24.dp),
            ) {
                Text("Send")
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Start the conversation",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(1.dp))
        Text(
            text = "Type a message below and the assistant will reply word-by-word.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
