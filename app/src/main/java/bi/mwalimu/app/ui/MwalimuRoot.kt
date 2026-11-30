package bi.mwalimu.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.data.ProgressRepository
import bi.mwalimu.app.data.SettingsRepository
import bi.mwalimu.app.data.model.LearningStats
import bi.mwalimu.app.data.model.QuizAttempt
import bi.mwalimu.app.orchestrator.TutorSessionController
import bi.mwalimu.app.orchestrator.tutorWelcomeMessage
import bi.mwalimu.app.ui.components.CalendarGlyph
import bi.mwalimu.app.ui.components.ChartGlyph
import bi.mwalimu.app.ui.components.ChatBubbleGlyph
import bi.mwalimu.app.ui.components.ExamGlyph
import bi.mwalimu.app.ui.components.TeacherGlyph
import bi.mwalimu.app.ui.screens.ChapterScreen
import bi.mwalimu.app.ui.screens.EvaluationScreen
import bi.mwalimu.app.ui.screens.HomeScreen
import bi.mwalimu.app.ui.screens.LessonScreen
import bi.mwalimu.app.ui.screens.LibraryScreen
import bi.mwalimu.app.ui.screens.ProgrammeScreen
import bi.mwalimu.app.ui.screens.ProgressScreen
import bi.mwalimu.app.ui.screens.QuizScreen
import bi.mwalimu.app.ui.screens.SettingsScreen
import bi.mwalimu.app.ui.screens.TutorScreen
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.White
import bi.mwalimu.voice.android.VoiceController
import kotlinx.coroutines.launch

private enum class MainTab(val label: String) {
    HOME("Accueil"),
    PROGRAMME("Programme"),
    TUTOR("Tuteur"),
    EVALUATION("Évaluation"),
    PROGRESS("Progrès"),
}

@Composable
fun MwalimuRoot(
    chapters: List<DemoChapter>,
    tutorSession: TutorSessionController,
    voice: VoiceController,
    progress: ProgressRepository,
    settings: SettingsRepository,
    onQuizCompleted: (chapterId: String, score: Int, total: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentTab by remember { mutableStateOf(MainTab.HOME.name) }
    var overlayStack by remember { mutableStateOf<List<String>>(emptyList()) }
    val overlay = overlayStack.lastOrNull()
    val progressRevision by progress.revision.collectAsState()
    var displayedChapters by remember(chapters) { mutableStateOf(chapters) }
    var stats by remember { mutableStateOf(LearningStats()) }
    var attempts by remember { mutableStateOf<List<QuizAttempt>>(emptyList()) }
    var todayStudyMinutes by remember { mutableStateOf(0) }
    val profile = settings.profile()
    val scope = rememberCoroutineScope()

    LaunchedEffect(chapters, progressRevision) {
        val percentages = runCatching { progress.chapterPercentages() }
            .getOrDefault(emptyMap())
        displayedChapters = chapters.map { chapter ->
            chapter.copy(
                progress = (percentages[chapter.id] ?: 0).coerceIn(0, 100) / 100f,
            )
        }
        stats = runCatching { progress.stats() }.getOrDefault(LearningStats())
        attempts = runCatching { progress.attempts() }.getOrDefault(emptyList())
        todayStudyMinutes = runCatching { progress.todayStudyMinutes() }.getOrDefault(0)
    }

    val selectedTab = remember(currentTab) {
        MainTab.entries.firstOrNull { it.name == currentTab } ?: MainTab.HOME
    }
    val screen = overlay ?: selectedTab.name

    BackHandler(enabled = overlayStack.isNotEmpty() || selectedTab != MainTab.HOME) {
        if (overlayStack.isNotEmpty()) {
            overlayStack = overlayStack.dropLast(1)
        } else {
            currentTab = MainTab.HOME.name
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Cream,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (overlayStack.isEmpty()) {
                MwalimuBottomBar(
                    selected = selectedTab,
                    onSelect = { tab ->
                        currentTab = tab.name
                        overlayStack = emptyList()
                    },
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            Crossfade(
                targetState = screen,
                animationSpec = tween(durationMillis = 200),
                label = "mwalimu-screen",
            ) { target ->
                when {
                    target.startsWith("chapter:") -> {
                        val chapterId = target.removePrefix("chapter:")
                        val chapter = displayedChapters.firstOrNull { it.id == chapterId }
                        val chapterNumber = displayedChapters.indexOfFirst { it.id == chapterId }
                            .let { if (it < 0) 1 else it + 1 }
                        ChapterScreen(
                            chapter = chapter,
                            chapterNumber = chapterNumber,
                            onBack = { overlayStack = overlayStack.dropLast(1) },
                            onStartLesson = {
                                overlayStack = overlayStack + "lesson:$chapterId"
                            },
                            onStartQuiz = {
                                overlayStack = overlayStack + "quiz:$chapterId"
                            },
                        )
                    }

                    target.startsWith("lesson:") -> {
                        val chapterId = target.removePrefix("lesson:")
                        LessonScreen(
                            chapters = displayedChapters,
                            tutorSession = tutorSession,
                            voice = voice,
                            startChapterId = chapterId,
                            studentName = profile.name,
                            onOpenChapter = {
                                overlayStack = overlayStack + "chapter:$it"
                            },
                            onStartQuiz = {
                                overlayStack = overlayStack + "quiz:$it"
                            },
                            onBack = { overlayStack = overlayStack.dropLast(1) },
                        )
                    }

                    target.startsWith("quiz:") -> {
                        val chapterId = target.removePrefix("quiz:")
                        val chapter = displayedChapters.firstOrNull { it.id == chapterId }
                        QuizScreen(
                            chapter = chapter,
                            onBack = { overlayStack = overlayStack.dropLast(1) },
                            onCompleted = { score, total ->
                                chapter?.let { onQuizCompleted(it.id, score, total) }
                            },
                        )
                    }

                    target == "library" -> LibraryScreen(
                        chapters = displayedChapters,
                        onOpenChapter = { overlayStack = overlayStack + "chapter:$it" },
                        onBack = { overlayStack = overlayStack.dropLast(1) },
                    )

                    target == "settings" -> SettingsScreen(
                        settings = settings,
                        onBack = { overlayStack = overlayStack.dropLast(1) },
                        onNameChanged = { name -> tutorSession.updateWelcomeMessage(name) },
                        onPreviewVoice = {
                            scope.launch {
                                voice.speak(
                                    "Bonjour. Je suis MWALIMU, ton professeur local. " +
                                        "Je peux t'expliquer tes leçons, même sans connexion.",
                                )
                            }
                        },
                    )

                    target == MainTab.HOME.name -> HomeScreen(
                        chapters = displayedChapters,
                        stats = stats,
                        studentName = profile.name,
                        dailyGoalMinutes = profile.dailyGoalMinutes,
                        onStartLesson = { overlayStack = listOf("lesson:$it") },
                        onOpenTutor = { currentTab = MainTab.TUTOR.name },
                        onOpenProgramme = { currentTab = MainTab.PROGRAMME.name },
                        onOpenEvaluation = { currentTab = MainTab.EVALUATION.name },
                        onOpenLibrary = { overlayStack = listOf("library") },
                        onOpenProgress = { currentTab = MainTab.PROGRESS.name },
                        onOpenSettings = { overlayStack = listOf("settings") },
                        onSpeakWelcome = {
                            scope.launch {
                                voice.speak(tutorWelcomeMessage(profile.name))
                            }
                        },
                        onStartQuiz = { overlayStack = listOf("quiz:$it") },
                    )

                    target == MainTab.PROGRAMME.name -> ProgrammeScreen(
                        chapters = displayedChapters,
                        studentName = profile.name,
                        dailyGoalMinutes = profile.dailyGoalMinutes,
                        todayStudyMinutes = todayStudyMinutes,
                        onOpenChapter = { overlayStack = listOf("chapter:$it") },
                        onStartLesson = { overlayStack = listOf("lesson:$it") },
                        onOpenLibrary = { overlayStack = listOf("library") },
                        onOpenProgress = { currentTab = MainTab.PROGRESS.name },
                        onOpenSettings = { overlayStack = listOf("settings") },
                    )

                    target == MainTab.TUTOR.name -> TutorScreen(
                        controller = tutorSession,
                        voice = voice,
                        onOpenSettings = { overlayStack = listOf("settings") },
                    )

                    target == MainTab.EVALUATION.name -> EvaluationScreen(
                        chapters = displayedChapters,
                        attempts = attempts,
                        onStartQuiz = { overlayStack = listOf("quiz:$it") },
                        onOpenSettings = { overlayStack = listOf("settings") },
                    )

                    target == MainTab.PROGRESS.name -> ProgressScreen(
                        chapters = displayedChapters,
                        progress = progress,
                        onOpenSettings = { overlayStack = listOf("settings") },
                    )

                    else -> HomeScreen(
                        chapters = displayedChapters,
                        stats = stats,
                        studentName = profile.name,
                        dailyGoalMinutes = profile.dailyGoalMinutes,
                        onStartLesson = { overlayStack = listOf("lesson:$it") },
                        onOpenTutor = { currentTab = MainTab.TUTOR.name },
                        onOpenProgramme = { currentTab = MainTab.PROGRAMME.name },
                        onOpenEvaluation = { currentTab = MainTab.EVALUATION.name },
                        onOpenLibrary = { overlayStack = listOf("library") },
                        onOpenProgress = { currentTab = MainTab.PROGRESS.name },
                        onOpenSettings = { overlayStack = listOf("settings") },
                        onSpeakWelcome = {
                            scope.launch {
                                voice.speak(tutorWelcomeMessage(profile.name))
                            }
                        },
                        onStartQuiz = { overlayStack = listOf("quiz:$it") },
                    )
                }
            }
        }
    }
}

@Composable
private fun MwalimuBottomBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .shadow(5.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(White)
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MainTab.entries.forEach { tab ->
                val active = tab == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(13.dp))
                        .background(if (active) Forest else Color.Transparent)
                        .clickable { onSelect(tab) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    NavIcon(
                        tab = tab,
                        tint = if (active) White else Color(0xFF94A3B8),
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = if (active) White else Muted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun NavIcon(
    tab: MainTab,
    tint: Color,
) {
    when (tab) {
        MainTab.HOME -> TeacherGlyph(tint = tint, modifier = Modifier.size(18.dp))
        MainTab.PROGRAMME -> CalendarGlyph(tint = tint, modifier = Modifier.size(18.dp))
        MainTab.TUTOR -> ChatBubbleGlyph(tint = tint, modifier = Modifier.size(18.dp))
        MainTab.EVALUATION -> ExamGlyph(tint = tint, modifier = Modifier.size(18.dp))
        MainTab.PROGRESS -> ChartGlyph(tint = tint, modifier = Modifier.size(18.dp))
    }
}
