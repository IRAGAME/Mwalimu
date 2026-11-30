package bi.mwalimu.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import bi.mwalimu.app.orchestrator.TutorSessionController
import bi.mwalimu.app.ui.components.BackGlyph
import bi.mwalimu.app.ui.components.BookGlyph
import bi.mwalimu.app.ui.components.IconBubble
import bi.mwalimu.app.ui.components.MicGlyph
import bi.mwalimu.app.ui.components.MwalimuAvatar
import bi.mwalimu.app.ui.components.MwalimuCard
import bi.mwalimu.app.ui.components.MwalimuProgressBar
import bi.mwalimu.app.ui.components.PauseGlyph
import bi.mwalimu.app.ui.components.Pill
import bi.mwalimu.app.ui.components.PlayGlyph
import bi.mwalimu.app.ui.components.RoundIconButton
import bi.mwalimu.app.ui.components.SkipBackGlyph
import bi.mwalimu.app.ui.components.SkipForwardGlyph
import bi.mwalimu.app.content.CHAPTER_COMPLETION_THRESHOLD
import bi.mwalimu.app.content.DemoBoardItem
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.voice.android.VoiceController
import bi.mwalimu.voice.android.VoiceStatus
import bi.mwalimu.app.ui.theme.Clay
import bi.mwalimu.app.ui.theme.ClaySoft
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.CreamDark
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestDeep
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Sun
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.White
import kotlinx.coroutines.launch

private data class LessonSegment(
    val step: String,
    val title: String,
    val text: String,
    val durationMs: Int,
    val boardItems: List<DemoBoardItem> = emptyList(),
)

private data class DemoQa(
    val question: String,
    val answer: String,
    val sources: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(
    chapters: List<DemoChapter>,
    tutorSession: TutorSessionController,
    voice: VoiceController,
    onOpenChapter: (String) -> Unit,
    onStartQuiz: (String) -> Unit,
    modifier: Modifier = Modifier,
    studentName: String = "",
    startChapterId: String? = null,
    onBack: (() -> Unit)? = null,
) {
    val defaultChapterId = chapters
        .firstOrNull {
            it.progress > 0f && it.progress < CHAPTER_COMPLETION_THRESHOLD
        }
        ?.id
        ?: chapters.firstOrNull()?.id
        ?: ""
    val initialChapterId = startChapterId ?: defaultChapterId

    var selectedChapterId by rememberSaveable(startChapterId) { mutableStateOf(initialChapterId) }
    var showPicker by remember { mutableStateOf(false) }
    val chapter = chapters.firstOrNull { it.id == selectedChapterId } ?: chapters.firstOrNull()
    val segments = remember(chapter?.id, studentName) {
        buildLessonScript(chapter, studentName)
    }
    val segment = segments.getOrNull(0)

    var index by remember(chapter?.id) { mutableStateOf(0) }
    var playbackToken by remember(chapter?.id) { mutableStateOf(0) }
    var isPlaying by remember(chapter?.id) { mutableStateOf(true) }
    var isFinished by remember(chapter?.id) { mutableStateOf(false) }
    var questionAnswer by remember(chapter?.id) { mutableStateOf<DemoQa?>(null) }
    var isAnswering by remember(chapter?.id) { mutableStateOf(false) }
    // Identifie la réponse attendue : une nouvelle dictée ou une navigation
    // invalide la réponse précédente encore en cours de génération.
    var answerToken by remember(chapter?.id) { mutableStateOf(0) }

    val voiceState by voice.state.collectAsState()
    var seenTranscriptRevision by remember { mutableStateOf(voiceState.transcriptRevision) }
    val context = LocalContext.current
    val current = segments.getOrNull(index) ?: segment
    val isListening = voiceState.isRecording || voiceState.isTranscribing

    val microphonePermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            voice.stopSpeaking()
            isPlaying = false
            playbackToken += 1
            questionAnswer = null
            isAnswering = false
            answerToken += 1
            voice.startRecording()
        } else {
            Toast.makeText(
                context,
                "Le microphone est nécessaire pour poser une question.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun beginDictation() {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            voice.stopSpeaking()
            isPlaying = false
            playbackToken += 1
            questionAnswer = null
            isAnswering = false
            answerToken += 1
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
        answerToken += 1
        val token = answerToken
        isAnswering = true
        questionAnswer = null
        val message = try {
            tutorSession.sendAsyncWithResult(transcript, InputType.VOICE_TRANSCRIPT)
                .await()
        } finally {
            if (token == answerToken) isAnswering = false
        }
        if (token != answerToken) return@LaunchedEffect
        val answer = message?.speechText
            ?: "Je n'ai pas pu préparer une réponse. Réessaie dans un instant."
        questionAnswer = DemoQa(
            question = transcript,
            answer = answer,
            sources = message?.sources.orEmpty(),
            warnings = message?.warnings.orEmpty(),
        )
        voice.speak(answer)
    }

    LaunchedEffect(
        chapter?.id,
        isPlaying,
        isFinished,
        isListening,
        questionAnswer,
        playbackToken,
    ) {
        if (!isPlaying || isFinished || isListening || questionAnswer != null) {
            return@LaunchedEffect
        }
        val requestToken = playbackToken
        val startIndex = index.coerceIn(0, segments.lastIndex)
        val completed = voice.speakSequence(
            texts = segments.map { segment -> segment.text },
            startIndex = startIndex,
            onSegmentStarted = { startedIndex -> index = startedIndex },
        )
        // Une navigation, une pause ou une question a remplacé cette lecture.
        if (requestToken != playbackToken) return@LaunchedEffect
        if (!completed) {
            isPlaying = false
            return@LaunchedEffect
        }
        isFinished = true
        isPlaying = false
    }

    val speaking = voiceState.isSpeaking || isListening || isAnswering ||
        (isPlaying && !isFinished && questionAnswer == null)
    val status = when {
        isFinished -> "Leçon terminée"
        voiceState.status == VoiceStatus.ERROR -> "Voix indisponible"
        voiceState.isRecording -> "Je t'écoute…"
        voiceState.isTranscribing -> "Je transcris…"
        isAnswering -> "Je réfléchis…"
        voiceState.isSpeaking -> "En train de parler…"
        questionAnswer != null -> "Réponse prête"
        isPlaying -> "Préparation de la voix…"
        else -> "En pause"
    }

    fun replay() {
        voice.stopSpeaking()
        index = 0
        playbackToken += 1
        isFinished = false
        questionAnswer = null
        isAnswering = false
        answerToken += 1
        isPlaying = true
    }

    fun goPrevious() {
        voice.stopSpeaking()
        if (index > 0) index -= 1
        playbackToken += 1
        isFinished = false
        questionAnswer = null
        isAnswering = false
        answerToken += 1
        isPlaying = true
    }

    fun goNext() {
        voice.stopSpeaking()
        if (index < segments.lastIndex) {
            index += 1
            isFinished = false
            isPlaying = true
        } else {
            isFinished = true
            isPlaying = false
        }
        playbackToken += 1
        questionAnswer = null
        isAnswering = false
        answerToken += 1
    }

    fun togglePlayback() {
        if (voiceState.isTranscribing) return
        if (isAnswering) {
            isAnswering = false
            answerToken += 1
        }
        if (isListening || questionAnswer != null) {
            if (voiceState.isRecording) voice.cancelRecording()
            voice.stopSpeaking()
            questionAnswer = null
            answerToken += 1
            playbackToken += 1
            isPlaying = true
            return
        }
        if (isFinished) {
            replay()
            return
        }
        if (isPlaying) {
            voice.stopSpeaking()
            playbackToken += 1
            isPlaying = false
        } else {
            playbackToken += 1
            isPlaying = true
        }
    }

    if (chapter == null || segments.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Cream)
                .statusBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Aucun cours disponible.",
                style = MaterialTheme.typography.titleMedium,
                color = Muted,
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val compact = maxHeight < 700.dp
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = ForestSoft.copy(alpha = 0.55f),
                radius = size.width * 0.58f,
                center = Offset(size.width * 1.05f, size.height * 0.12f),
            )
            drawCircle(
                color = SunSoft.copy(alpha = 0.48f),
                radius = size.width * 0.42f,
                center = Offset(size.width * -0.08f, size.height * 0.88f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            LessonHeader(
                chapter = chapter,
                onChangeChapter = { showPicker = true },
                onOpenChapter = { onOpenChapter(chapter.id) },
                onBack = onBack,
            )

            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

            LessonProgress(
                index = index,
                total = segments.size,
                accent = chapter.accent,
            )

            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

            val activeSegment = current ?: segments.first()

            BoardStage(
                segment = activeSegment,
                index = index,
                total = segments.size,
                status = status,
                speaking = speaking,
                compact = compact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )

            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

            when {
                isListening -> ListeningCard(
                    isTranscribing = voiceState.isTranscribing,
                    onStop = ::stopDictation,
                    maxLines = if (compact) 3 else 4,
                )

                questionAnswer != null -> QuestionAnswerCard(
                    qa = questionAnswer!!,
                    onResume = {
                        voice.stopSpeaking()
                        questionAnswer = null
                        playbackToken += 1
                        isPlaying = true
                    },
                    maxLines = if (compact) 4 else 5,
                )

                isFinished -> LessonCompleteCard(
                    chapter = chapter,
                    maxLines = if (compact) 3 else 4,
                    studentName = studentName,
                )

                else -> SubtitleBar(
                    segment = activeSegment,
                    index = index,
                    total = segments.size,
                    accent = chapter.accent,
                    maxLines = if (compact) 2 else 3,
                )
            }

            voiceState.error?.let { message ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Clay,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            voiceState.transcriptWarning?.let { message ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

            if (isFinished) {
                CompletionActions(
                    onStartQuiz = { onStartQuiz(chapter.id) },
                    onReplay = { replay() },
                )
            } else {
                LessonControls(
                    isPlaying = isPlaying,
                    isListening = isListening,
                    onPrevious = { goPrevious() },
                    onPlayPause = { togglePlayback() },
                    onNext = { goNext() },
                    onMic = {
                        if (voiceState.isRecording) {
                            stopDictation()
                        } else if (!voiceState.isTranscribing) {
                            beginDictation()
                        }
                    },
                )
            }

            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
        }
    }

    if (showPicker) {
        ModalBottomSheet(
            onDismissRequest = { showPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Cream,
        ) {
            ChapterPicker(
                chapters = chapters,
                selectedId = chapter.id,
                onSelect = { id ->
                    selectedChapterId = id
                    showPicker = false
                },
            )
        }
    }
}

@Composable
private fun LessonHeader(
    chapter: DemoChapter,
    onChangeChapter: () -> Unit,
    onOpenChapter: () -> Unit,
    onBack: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            RoundIconButton(
                onClick = onBack,
                background = White,
                contentDescription = "Retour",
            ) {
                BackGlyph(tint = Ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Pill(
                    text = "MODE COURS",
                    background = ForestSoft,
                    contentColor = Forest,
                )
                Pill(
                    text = "VOIX LOCALE",
                    background = SunSoft,
                    contentColor = Clay,
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = chapter.shortTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            chapter.contentNotice?.let { notice ->
                Spacer(Modifier.height(3.dp))
                Text(
                    text = notice,
                    style = MaterialTheme.typography.labelSmall,
                    color = Clay,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        RoundIconButton(
            onClick = onChangeChapter,
            background = White,
            contentDescription = "Changer de cours",
        ) {
            BookGlyph(tint = Forest)
        }
        Spacer(Modifier.width(8.dp))
        RoundIconButton(
            onClick = onOpenChapter,
            background = Forest,
            contentDescription = "Lire le cours écrit",
        ) {
            Text(
                text = "Aa",
                style = MaterialTheme.typography.labelLarge,
                color = White,
            )
        }
    }
}

@Composable
private fun LessonProgress(
    index: Int,
    total: Int,
    accent: Color,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "ÉTAPE ${index + 1} SUR $total",
                style = MaterialTheme.typography.labelMedium,
                color = Muted,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${((index + 1) * 100 / total)} %",
                style = MaterialTheme.typography.labelMedium,
                color = Forest,
            )
        }
        Spacer(Modifier.height(5.dp))
        MwalimuProgressBar(
            progress = (index + 1).toFloat() / total.toFloat(),
            height = 5.dp,
            color = accent,
            trackColor = CreamDark,
        )
    }
}

@Composable
private fun BoardStage(
    segment: LessonSegment,
    index: Int,
    total: Int,
    status: String,
    speaking: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val boardTexts = remember(segment) {
        if (segment.boardItems.isNotEmpty()) segment.boardItems.map { it.text }
        else listOf(segment.title)
    }
    val totalChars = remember(boardTexts) { boardTexts.sumOf { it.length }.coerceAtLeast(1) }
    var revealedChars by remember(segment) { mutableIntStateOf(0) }
    LaunchedEffect(segment) {
        revealedChars = 0
        val durationMs = segment.durationMs.coerceAtLeast(1200)
        val stepMs = (durationMs.toLong() / totalChars.toLong()).coerceIn(12L, 70L)
        while (revealedChars < totalChars) {
            delay(stepMs)
            val step = if (totalChars > 280) 2 else 1
            revealedChars = (revealedChars + step).coerceAtMost(totalChars)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(ForestDeep),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 16.dp,
                    end = if (compact) 64.dp else 76.dp,
                    top = 14.dp,
                    bottom = 14.dp,
                )
                .verticalScroll(rememberScrollState()),
        ) {
            Pill(
                text = "TABLEAU",
                background = White.copy(alpha = 0.16f),
                contentColor = Cream,
            )
            Spacer(Modifier.height(10.dp))

            var remaining = revealedChars
            if (segment.boardItems.isNotEmpty()) {
                segment.boardItems.forEachIndexed { itemIndex, item ->
                    val visible = item.text.take(remaining.coerceAtLeast(0))
                    remaining -= item.text.length
                    if (visible.isNotEmpty() || itemIndex == 0) {
                        val isHeading = item.style.equals("HEADING", ignoreCase = true)
                        Text(
                            text = visible,
                            style = if (isHeading) {
                                MaterialTheme.typography.headlineSmall
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            color = if (isHeading) White else Cream,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (itemIndex < segment.boardItems.lastIndex && visible.length == item.text.length) {
                            Spacer(Modifier.height(if (isHeading) 10.dp else 8.dp))
                        }
                    }
                    if (remaining <= 0) return@forEachIndexed
                }
            } else {
                Text(
                    text = boardTexts.first().take(revealedChars),
                    style = MaterialTheme.typography.headlineSmall,
                    color = White,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (speaking) {
                    Box(
                        Modifier
                            .size(if (compact) 50.dp else 58.dp)
                            .clip(CircleShape)
                            .background(Sun.copy(alpha = 0.18f))
                    )
                }
                MwalimuAvatar(size = if (compact) 40.dp else 46.dp)
            }
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (speaking) Sun else Cream.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
private fun AvatarHalo(
    size: Dp,
    speaking: Boolean,
) {
    val transition = rememberInfiniteTransition(label = "avatar-halo")
    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "avatar-pulse",
    )
    val glow by transition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "avatar-glow",
    )

    Canvas(Modifier.size(size)) {
        if (speaking) {
            drawCircle(
                color = Sun.copy(alpha = glow),
                radius = this.size.minDimension * 0.5f * pulse,
            )
            drawCircle(
                color = Sun.copy(alpha = 0.2f),
                radius = this.size.minDimension * 0.46f * pulse,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.dp.toPx(),
                ),
            )
        } else {
            drawCircle(
                color = ForestSoft.copy(alpha = 0.55f),
                radius = this.size.minDimension * 0.48f,
            )
        }
    }
}

@Composable
private fun VoiceBars(
    active: Boolean,
    tint: Color,
) {
    val transition = rememberInfiniteTransition(label = "voice-bars")
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(4) { index ->
            val animatedHeight by transition.animateFloat(
                initialValue = 4f,
                targetValue = 13f + index * 2f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 340 + index * 70),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "voice-bar-$index",
            )
            Box(
                Modifier
                    .width(2.5.dp)
                    .height(if (active) animatedHeight.dp else 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(tint.copy(alpha = if (active) 0.85f else 0.35f))
            )
        }
    }
}

@Composable
private fun SubtitleBar(
    segment: LessonSegment,
    index: Int,
    total: Int,
    accent: Color,
    maxLines: Int,
) {
    MwalimuCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 14.dp,
    ) {
        AnimatedContent(
            targetState = segment,
            transitionSpec = {
                fadeIn(tween(220)) togetherWith fadeOut(tween(120))
            },
            label = "lesson-subtitle-bar",
        ) { currentSegment ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .width(3.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(accent)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = currentSegment.step,
                        style = MaterialTheme.typography.labelMedium,
                        color = Forest,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${index + 1}/$total",
                        style = MaterialTheme.typography.labelSmall,
                        color = Muted,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = currentSegment.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ink,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ListeningCard(
    isTranscribing: Boolean,
    onStop: () -> Unit,
    maxLines: Int,
) {
    MwalimuCard(
        containerColor = ClaySoft,
        modifier = Modifier.heightIn(min = 132.dp),
        contentPadding = 16.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Clay),
                contentAlignment = Alignment.Center,
            ) {
                MicGlyph(tint = White, modifier = Modifier.size(23.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (isTranscribing) "Je transcris…" else "Je t'écoute…",
                    style = MaterialTheme.typography.titleLarge,
                    color = Clay,
                )
                Text(
                    text = if (isTranscribing) {
                        "Le moteur vocal local analyse ta question."
                    } else {
                        "Pose ta question naturellement : l'écoute s'arrête après un silence. Tu peux aussi toucher Arrêter."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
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
}

@Composable
private fun QuestionAnswerCard(
    qa: DemoQa,
    onResume: () -> Unit,
    maxLines: Int,
) {
    MwalimuCard(
        modifier = Modifier.heightIn(min = 132.dp),
        contentPadding = 16.dp,
    ) {
        Column {
            Pill(
                text = "TA QUESTION",
                background = CreamDark,
                contentColor = Muted,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = qa.question,
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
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
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "MWALIMU",
                    style = MaterialTheme.typography.labelMedium,
                    color = Forest,
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = qa.answer,
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
            qa.sources.take(2).forEach { source ->
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Source : $source",
                    style = MaterialTheme.typography.labelSmall,
                    color = Forest,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            qa.warnings.take(2).forEach { warning ->
                Spacer(Modifier.height(5.dp))
                Text(
                    text = warning,
                    style = MaterialTheme.typography.labelSmall,
                    color = Clay,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Reprendre la leçon",
                style = MaterialTheme.typography.labelLarge,
                color = Forest,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onResume)
                    .padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun LessonCompleteCard(
    chapter: DemoChapter,
    maxLines: Int,
    studentName: String,
) {
    MwalimuCard(
        containerColor = SunSoft,
        modifier = Modifier.heightIn(min = 132.dp),
        contentPadding = 16.dp,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconBubble(
                emoji = "🎉",
                background = White.copy(alpha = 0.72f),
                size = 48.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = bravoText(studentName),
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tu as terminé la leçon « ${chapter.shortTitle} ». Teste maintenant ce que tu as retenu avec un petit quiz.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                    maxLines = maxLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LessonControls(
    isPlaying: Boolean,
    isListening: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onMic: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top,
    ) {
        ControlButton(
            label = "Précédent",
            background = White,
            tint = Ink,
            onClick = onPrevious,
        ) {
            SkipBackGlyph(tint = Ink, modifier = Modifier.size(18.dp))
        }

        ControlButton(
            label = if (isPlaying) "Pause" else "Écouter",
            background = if (isPlaying) Sun else Forest,
            tint = if (isPlaying) ForestDeep else White,
            size = 68.dp,
            onClick = onPlayPause,
        ) {
            if (isPlaying) {
                PauseGlyph(
                    tint = ForestDeep,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                PlayGlyph(
                    tint = White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        ControlButton(
            label = "Suivant",
            background = White,
            tint = Ink,
            onClick = onNext,
        ) {
            SkipForwardGlyph(tint = Ink, modifier = Modifier.size(18.dp))
        }

        ControlButton(
            label = if (isListening) "J'écoute" else "Question",
            background = if (isListening) Clay else ClaySoft,
            tint = if (isListening) White else Clay,
            onClick = onMic,
        ) {
            MicGlyph(
                tint = if (isListening) White else Clay,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun ControlButton(
    label: String,
    background: Color,
    tint: Color,
    onClick: () -> Unit,
    size: Dp = 50.dp,
    content: @Composable () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(background)
                .clickable(onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (tint == White) Forest else Muted,
            maxLines = 1,
        )
    }
}

@Composable
private fun CompletionActions(
    onStartQuiz: () -> Unit,
    onReplay: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = onStartQuiz,
            modifier = Modifier
                .weight(1f)
                .height(54.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Forest,
                contentColor = White,
            ),
        ) {
            Text(
                text = "Faire le quiz",
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Button(
            onClick = onReplay,
            modifier = Modifier
                .weight(0.9f)
                .height(54.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = White,
                contentColor = Forest,
            ),
        ) {
            PlayGlyph(tint = Forest, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Réécouter",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun ChapterPicker(
    chapters: List<DemoChapter>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text(
            text = "Choisir un cours",
            style = MaterialTheme.typography.titleLarge,
            color = Ink,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "Tous les cours sont disponibles hors ligne.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(14.dp))
        chapters.forEach { chapter ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (chapter.id == selectedId) White else CreamDark.copy(alpha = 0.55f))
                    .clickable { onSelect(chapter.id) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBubble(
                    emoji = chapter.emoji,
                    background = chapter.accentSoft,
                    size = 42.dp,
                )
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = chapter.shortTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                    Text(
                        text = "${chapter.subjectLabel} • ${(chapter.progress * 100).toInt()} % • ${chapter.duration}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
                if (chapter.id == selectedId) {
                    Pill(
                        text = "En cours",
                        background = ForestSoft,
                        contentColor = Forest,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

private fun buildLessonScript(
    chapter: DemoChapter?,
    studentName: String,
): List<LessonSegment> {
    if (chapter == null) return emptyList()
    val welcomeText = "${bonjourText(studentName)} Je suis content de te retrouver. Aujourd'hui, je vais te présenter le cours « ${chapter.title} ». " +
        "Installe-toi bien et prends une grande respiration : on va avancer tranquillement, pas à pas, comme en classe. " +
        "Je vais parfois te demander de répéter une phrase après moi, ou de vérifier si tu as compris. " +
        "Tu peux mettre en pause, revenir en arrière ou me poser une question quand tu veux. On y va ?"
    return buildList {
        add(
            LessonSegment(
                step = "BIENVENUE",
                title = "Aujourd'hui : ${chapter.title}",
                text = welcomeText,
                durationMs = durationFor(welcomeText),
            )
        )
        // Un seul bloc audio par partie : le tuteur ne coupe plus la parole
        // entre deux phrases. Les six premières parties expliquent la règle ;
        // l'exemple et les questions viennent après, dans l'ordre de la classe.
        val teachingSections = chapter.sections.dropLast(1)
        teachingSections.forEachIndexed { index, section ->
            add(
                LessonSegment(
                    step = "COURS • ${index + 1}/${chapter.sections.size}",
                    title = section.heading,
                    text = section.body,
                    durationMs = durationFor(section.body),
                    boardItems = section.boardItems,
                )
            )
        }
        val exampleText = (listOf(chapter.example.statement) + chapter.example.steps + chapter.example.answer)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        if (exampleText.isNotBlank()) {
            val exampleBoardItems = buildList {
                if (chapter.example.statement.isNotBlank()) {
                    add(DemoBoardItem(text = chapter.example.statement, style = "BODY"))
                }
                chapter.example.steps.filter { it.isNotBlank() }.forEach { step ->
                    add(DemoBoardItem(text = "• $step", style = "NOTE"))
                }
                if (chapter.example.answer.isNotBlank()) {
                    add(DemoBoardItem(text = chapter.example.answer, style = "BODY"))
                }
            }
            add(
                LessonSegment(
                    step = "EXEMPLE",
                    title = "On essaie ensemble",
                    text = exampleText,
                    durationMs = durationFor(exampleText),
                    boardItems = exampleBoardItems,
                )
            )
        }
        chapter.sections.lastOrNull()?.let { questionsSection ->
            add(
                LessonSegment(
                    step = "COURS • ${chapter.sections.size}/${chapter.sections.size}",
                    title = questionsSection.heading,
                    text = questionsSection.body,
                    durationMs = durationFor(questionsSection.body),
                    boardItems = questionsSection.boardItems,
                )
            )
        }
        val closingText = "${bravoText(studentName)} Tu as bien travaillé. Tu viens de terminer la leçon « ${chapter.title} ». " +
            "Avant de passer au quiz, prends un instant pour repenser à ce que tu as retenu. " +
            "Si une idée reste floue, tu peux réécouter la partie qui te gêne ou poser une question au tuteur. " +
            "Quand tu te sens prête, lance le petit quiz. Je suis fier de toi : chaque effort compte."
        add(
            LessonSegment(
                step = "FIN",
                title = bravoText(studentName),
                text = closingText,
                durationMs = durationFor(closingText),
            )
        )
    }
}

private fun bonjourText(name: String): String {
    val trimmed = name.trim()
    return if (trimmed.isBlank()) "Bonjour !" else "Bonjour $trimmed !"
}

private fun bravoText(name: String): String {
    val trimmed = name.trim()
    return if (trimmed.isBlank()) "Bravo !" else "Bravo, $trimmed !"
}

private fun durationFor(text: String): Int =
    (text.length * 48 + 1800).coerceIn(3600, 9000)
