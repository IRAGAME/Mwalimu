package bi.mwalimu.app.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import bi.mwalimu.app.orchestrator.TutorMessage
import bi.mwalimu.app.orchestrator.TutorSessionController
import bi.mwalimu.app.ui.components.ChatBubbleGlyph
import bi.mwalimu.app.ui.components.MicGlyph
import bi.mwalimu.app.ui.components.MwalimuAvatar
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
import bi.mwalimu.app.ui.theme.Outline
import bi.mwalimu.app.ui.theme.Success
import bi.mwalimu.app.ui.theme.SuccessSoft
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
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val uiState by controller.state.collectAsState()
    val voiceState by voice.state.collectAsState()
    var input by remember { mutableStateOf("") }
    var inputFromVoice by remember { mutableStateOf(false) }
    var seenTranscriptRevision by remember { mutableStateOf(voiceState.transcriptRevision) }
    var lastSpokenMessageId by remember { mutableStateOf(0L) }
    var restoredBaselineId by remember { mutableStateOf(0L) }
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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
        controller.sendAsync(
            text,
            if (voiceInput) InputType.VOICE_TRANSCRIPT else InputType.TEXT,
        )
    }

    LaunchedEffect(uiState.messages.size, isBusy) {
        val itemCount = uiState.messages.size +
            if (uiState.messages.isNotEmpty()) 1 else 0 +
            if (isBusy) 1 else 0
        if (itemCount > 0) {
            listState.animateScrollToItem(itemCount - 1)
        }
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
        TutorHeader(onOpenSettings = onOpenSettings)
        TeacherCard()

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (uiState.messages.isNotEmpty()) {
                item(key = "date") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Aujourd’hui",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = Muted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(CreamDark)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            items(uiState.messages, key = { message -> message.id }) { message ->
                ChatBubble(
                    message = message,
                    onListen = {
                        scope.launch {
                            voice.speak(message.speechText)
                        }
                    },
                )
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
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )
        }

        voiceState.transcriptWarning?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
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
private fun TutorHeader(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "Tuteur",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Ink,
            )
            Text(
                text = "Ton professeur local, disponible hors ligne.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = Muted,
            )
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .shadow(2.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(White)
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = "Réglages",
                tint = Ink,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun TeacherCard() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .shadow(3.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(White)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MwalimuAvatar(size = 38.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "MWALIMU",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = Ink,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Success)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Disponible",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = Muted,
                )
            }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(SuccessSoft)
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChatBubbleGlyph(tint = Success, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                text = "En ligne",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Success,
            )
        }
    }
}

@Composable
private fun ChatBubble(
    message: TutorMessage,
    onListen: () -> Unit,
) {
    val context = LocalContext.current
    if (message.fromUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .shadow(3.dp, RoundedCornerShape(18.dp, 18.dp, 5.dp, 18.dp))
                    .clip(RoundedCornerShape(18.dp, 18.dp, 5.dp, 18.dp))
                    .background(Forest)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
            ) {
                RichText(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = White,
                )
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            MwalimuAvatar(size = 28.dp)
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "MWALIMU",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Muted,
                    modifier = Modifier.padding(start = 2.dp, bottom = 5.dp),
                )
                Column(
                    modifier = Modifier
                        .shadow(2.dp, RoundedCornerShape(17.dp))
                        .clip(RoundedCornerShape(17.dp))
                        .background(White)
                        .border(1.dp, Outline, RoundedCornerShape(17.dp))
                        .padding(horizontal = 11.dp, vertical = 10.dp),
                ) {
                    RichText(
                        text = message.text,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp),
                        color = Ink,
                    )
                    if (message.sources.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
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
                            color = Clay,
                        )
                    }
                }
                Row(
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Copier",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = Muted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as? ClipboardManager
                                if (clipboard == null) {
                                    Toast.makeText(context, "Presse-papiers indisponible.", Toast.LENGTH_SHORT).show()
                                } else {
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Réponse", message.text))
                                    Toast.makeText(context, "Réponse copiée.", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                    Text(
                        text = "Écouter",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = Forest,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onListen)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TypingBubble() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        MwalimuAvatar(size = 28.dp)
        Spacer(Modifier.width(7.dp))
        Column {
            Text(
                text = "MWALIMU",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Muted,
                modifier = Modifier.padding(start = 2.dp, bottom = 5.dp),
            )
            Row(
                modifier = Modifier
                    .shadow(2.dp, RoundedCornerShape(17.dp))
                    .clip(RoundedCornerShape(17.dp))
                    .background(White)
                    .border(1.dp, Outline, RoundedCornerShape(17.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp),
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
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Muted.copy(alpha = alpha))
                    )
                }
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
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
        color = Forest,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(White)
            .border(1.dp, Outline, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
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
            .padding(horizontal = 16.dp, vertical = 4.dp)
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
                    "Parle naturellement ; l'écoute s'arrête après un silence."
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
            .padding(bottom = 10.dp)
            .shadow(3.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(White)
            .padding(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (isListening) Clay else Cream)
                .clickable(onClick = onMicClick)
                .semantics {
                    contentDescription = if (isListening) "Arrêter la dictée" else "Dicter une question"
                },
            contentAlignment = Alignment.Center,
        ) {
            MicGlyph(
                tint = if (isListening) White else Forest,
                modifier = Modifier.size(19.dp),
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 9.dp, vertical = 8.dp),
            textStyle = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.sp,
                color = Ink,
            ),
            cursorBrush = SolidColor(Forest),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            decorationBox = { innerTextField ->
                Box {
                    if (value.isBlank()) {
                        Text(
                            text = "Pose ta question à ton professeur…",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = Color(0xFF94A3B8),
                        )
                    }
                    innerTextField()
                }
            },
        )
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (canSend) Forest else CreamDark)
                .clickable(enabled = canSend, onClick = onSend)
                .semantics { contentDescription = "Envoyer la question" },
            contentAlignment = Alignment.Center,
        ) {
            SendGlyph(
                tint = if (canSend) White else Muted,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
