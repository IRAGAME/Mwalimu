package bi.mwalimu.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import bi.mwalimu.app.orchestrator.TutorMessage
import bi.mwalimu.app.orchestrator.TutorSessionController
import bi.mwalimu.app.ui.components.ChatBubbleGlyph
import bi.mwalimu.app.ui.components.MicGlyph
import bi.mwalimu.app.ui.components.OfflineBadge
import bi.mwalimu.app.ui.components.Pill
import bi.mwalimu.app.ui.components.RichText
import bi.mwalimu.app.ui.components.SendGlyph
import bi.mwalimu.app.ui.components.SourceChip
import bi.mwalimu.app.ui.theme.Clay
import bi.mwalimu.app.ui.theme.ClaySoft
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.CreamDark
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.White
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.voice.android.VoiceController
import kotlinx.coroutines.launch

private val suggestions = listOf(
    "Quelles sont les qualités d'un entrepreneur ?",
    "Qu'est-ce que la créativité ?",
    "Quand écrit-on leur ou leurs ?",
    "Comment prononce-t-on leur et leurs ?",
    "Pourquoi la détermination est-elle importante ?",
)

@Composable
fun TutorScreen(
    controller: TutorSessionController,
    voice: VoiceController,
    modifier: Modifier = Modifier,
) {
    val uiState by controller.state.collectAsState()
    val voiceState by voice.state.collectAsState()
    var input by remember { mutableStateOf("") }
    var inputFromVoice by remember { mutableStateOf(false) }
    var seenTranscriptRevision by remember { mutableStateOf(voiceState.transcriptRevision) }
    var lastSpokenMessageId by remember { mutableStateOf(0L) }
    // Les réponses restaurées ne sont pas relues au démarrage : seule une
    // nouvelle réponse produite pendant cette session déclenche la voix.
    var restoredBaselineId by remember { mutableStateOf(0L) }
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val isBusy = uiState.isSending || uiState.isRestoring
    val isListening = voiceState.isRecording || voiceState.isTranscribing

    val microphonePermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            voice.startRecording()
        } else {
            Toast.makeText(
                context,
                "Le microphone est nécessaire pour la dictée.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        controller.restore()
    }

    fun beginDictation() {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            voice.stopSpeaking()
            voice.startRecording()
        } else {
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun stopDictation() {
        voice.stopRecordingAndTranscribeAsync()
    }

    LaunchedEffect(voiceState.transcriptRevision) {
        if (voiceState.transcriptRevision <= seenTranscriptRevision) {
            return@LaunchedEffect
        }
        seenTranscriptRevision = voiceState.transcriptRevision
        val transcript = voiceState.lastTranscript ?: return@LaunchedEffect
        input = transcript
        inputFromVoice = true
    }

    fun sendMessage(raw: String = input, voiceInput: Boolean = inputFromVoice) {
        val text = raw.trim()
        if (text.isEmpty() || isBusy) return
        voice.stopSpeaking()
        input = ""
        inputFromVoice = false
        focusManager.clearFocus()
        // Le tour est lancé dans la portée de l'application : il continue même
        // si l'activité est recréée pendant une génération locale longue.
        controller.sendAsync(
            text,
            if (voiceInput) InputType.VOICE_TRANSCRIPT else InputType.TEXT,
        )
    }


    LaunchedEffect(uiState.messages.size, isBusy) {
        val target = (uiState.messages.size - 1 + if (isBusy) 1 else 0).coerceAtLeast(0)
        if (uiState.messages.isNotEmpty()) listState.animateScrollToItem(target)
    }

    LaunchedEffect(uiState.isRestoring) {
        if (!uiState.isRestoring) {
            val lastId = uiState.messages.lastOrNull()?.id ?: 0L
            restoredBaselineId = lastId
            lastSpokenMessageId = lastId
        }
    }

    LaunchedEffect(uiState.messages.lastOrNull()?.id, uiState.isRestoring) {
        if (uiState.isRestoring) return@LaunchedEffect
        val last = uiState.messages.lastOrNull() ?: return@LaunchedEffect
        if (!last.fromUser &&
            last.id != lastSpokenMessageId &&
            last.id > restoredBaselineId
        ) {
            lastSpokenMessageId = last.id
            voice.speak(last.speechText)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding()
            .imePadding(),
    ) {
        TutorHeader()

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(uiState.messages, key = { message -> message.id }) { message ->
                ChatBubble(message)
            }
            if (isBusy) {
                item(key = "typing") {
                    TypingBubble()
                }
            }
        }

        AnimatedVisibility(visible = isListening) {
            ListeningPanel(
                isTranscribing = voiceState.isTranscribing,
                onStop = ::stopDictation,
            )
        }

        voiceState.error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Clay,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
            )
        }

        voiceState.transcriptWarning?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 2.dp),
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        ) {
            items(suggestions) { suggestion ->
                SuggestionChip(
                    text = suggestion,
                    onClick = { sendMessage(suggestion, voiceInput = false) },
                )
            }
        }

        ChatComposer(
            value = input,
            onValueChange = {
                input = it
                inputFromVoice = false
            },
            isListening = voiceState.isRecording,
            canSend = input.isNotBlank() && !isBusy,
            onMicClick = {
                when {
                    voiceState.isRecording -> stopDictation()
                    voiceState.isTranscribing -> Unit
                    else -> beginDictation()
                }
            },
            onSend = { sendMessage() },
        )
    }
}

@Composable
private fun TutorHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Forest),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "M",
                style = MaterialTheme.typography.titleLarge,
                color = White,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "MWALIMU",
                style = MaterialTheme.typography.titleLarge,
                color = Ink,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OfflineBadge()
                Pill(
                    text = "ORCHESTRATEUR",
                    background = SunSoft,
                    contentColor = Clay,
                )
            }
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(ForestSoft),
            contentAlignment = Alignment.Center,
        ) {
            ChatBubbleGlyph(
                tint = Forest,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ChatBubble(message: TutorMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!message.fromUser) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Forest),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "M",
                    style = MaterialTheme.typography.labelMedium,
                    color = White,
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(
                    if (message.fromUser) {
                        RoundedCornerShape(20.dp, 20.dp, 5.dp, 20.dp)
                    } else {
                        RoundedCornerShape(20.dp, 20.dp, 20.dp, 5.dp)
                    }
                )
                .background(if (message.fromUser) Forest else White)
                .padding(horizontal = 15.dp, vertical = 12.dp),
        ) {
            RichText(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (message.fromUser) White else Ink,
            )
            if (message.sources.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    message.sources.take(2).forEach { source ->
                        SourceChip(title = source)
                    }
                }
            }
            if (message.warnings.isNotEmpty()) {
                Spacer(Modifier.height(7.dp))
                Text(
                    text = message.warnings.first(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.fromUser) White.copy(alpha = 0.7f) else Clay,
                )
            }
        }
    }
}

@Composable
private fun TypingBubble() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Forest),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "M",
                style = MaterialTheme.typography.labelMedium,
                color = White,
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 5.dp))
                .background(White)
                .padding(horizontal = 16.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val transition = rememberInfiniteTransition(label = "typing")
            repeat(3) { index ->
                val alpha by transition.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = 550,
                            delayMillis = index * 110,
                            easing = FastOutSlowInEasing,
                        ),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "dot-$index",
                )
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Muted.copy(alpha = alpha))
                )
            }
        }
    }
}

@Composable
private fun SuggestionChip(
    text: String,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = Forest,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(White)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun ListeningPanel(
    isTranscribing: Boolean,
    onStop: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(ClaySoft)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Waveform(color = Clay)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (isTranscribing) "Je transcris…" else "Je t'écoute…",
                style = MaterialTheme.typography.titleMedium,
                color = Clay,
            )
            Text(
                text = if (isTranscribing) {
                    "Le moteur vocal local analyse ta phrase."
                } else {
                    "Parle naturellement ; l'écoute s'arrête après un silence. Tu peux aussi toucher Arrêter."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        Text(
            text = "Arrêter",
            style = MaterialTheme.typography.labelLarge,
            color = Clay,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onStop)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun Waveform(color: Color) {
    val transition = rememberInfiniteTransition(label = "waveform")
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(5) { index ->
            val barHeight by transition.animateFloat(
                initialValue = 6f,
                targetValue = 22f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 420 + index * 80,
                        easing = FastOutSlowInEasing,
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "wave-$index",
            )
            Box(
                Modifier
                    .width(3.dp)
                    .height(barHeight.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

@Composable
private fun ChatComposer(
    value: String,
    onValueChange: (String) -> Unit,
    isListening: Boolean,
    canSend: Boolean,
    onMicClick: () -> Unit,
    onSend: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(White)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (isListening) Clay else Cream)
                .clickable(onClick = onMicClick)
                .semantics {
                    contentDescription = if (isListening) "Arrêter la dictée" else "Dicter une question"
                },
            contentAlignment = Alignment.Center,
        ) {
            MicGlyph(
                tint = if (isListening) White else Forest,
                modifier = Modifier.size(21.dp),
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
            cursorBrush = SolidColor(Forest),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            decorationBox = { innerTextField ->
                Box {
                    if (value.isBlank()) {
                        Text(
                            text = "Écris ta question…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Muted.copy(alpha = 0.7f),
                        )
                    }
                    innerTextField()
                }
            },
        )
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (canSend) Forest else CreamDark)
                .clickable(enabled = canSend, onClick = onSend)
                .semantics { contentDescription = "Envoyer la question" },
            contentAlignment = Alignment.Center,
        ) {
            SendGlyph(
                tint = if (canSend) White else Muted,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}
