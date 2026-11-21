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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import bi.mwalimu.app.ui.components.BookGlyph
import bi.mwalimu.app.ui.components.ChartGlyph
import bi.mwalimu.app.ui.components.ChatBubbleGlyph
import bi.mwalimu.app.ui.components.MicGlyph
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.data.ProgressRepository
import bi.mwalimu.app.ui.screens.ChapterScreen
import bi.mwalimu.app.ui.screens.LessonScreen
import bi.mwalimu.app.ui.screens.LibraryScreen
import bi.mwalimu.app.ui.screens.ProgressScreen
import bi.mwalimu.app.ui.screens.QuizScreen
import bi.mwalimu.app.orchestrator.TutorSessionController
import bi.mwalimu.voice.android.VoiceController
import bi.mwalimu.app.ui.screens.TutorScreen
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.ForestDeep
import bi.mwalimu.app.ui.theme.Sun
import bi.mwalimu.app.ui.theme.White

private enum class MainTab(val label: String) {
    LESSON("Cours"),
    TUTOR("Tuteur"),
    LIBRARY("Biblio"),
    PROGRESS("Progrès"),
}

@Composable
fun MwalimuRoot(
    chapters: List<DemoChapter>,
    tutorSession: TutorSessionController,
    voice: VoiceController,
    progress: ProgressRepository,
    onQuizCompleted: (chapterId: String, score: Int, total: Int) -> Unit,
    modifier: Modifier = Modifier,
    studentName: String = "",
) {
    var currentTab by rememberSaveable { mutableStateOf(MainTab.LESSON.name) }
    var overlay by rememberSaveable { mutableStateOf<String?>(null) }
    var quizReturnsToLesson by rememberSaveable { mutableStateOf(false) }
    val progressRevision by progress.revision.collectAsState()
    var displayedChapters by remember(chapters) { mutableStateOf(chapters) }

    LaunchedEffect(chapters, progressRevision) {
        val percentages = runCatching { progress.chapterPercentages() }
            .getOrDefault(emptyMap())
        displayedChapters = chapters.map { chapter ->
            chapter.copy(
                progress = (percentages[chapter.id] ?: 0).coerceIn(0, 100) / 100f,
            )
        }
    }

    val selectedTab = remember(currentTab) {
        MainTab.entries.firstOrNull { it.name == currentTab } ?: MainTab.LESSON
    }
    val screen = overlay ?: selectedTab.name

    BackHandler(enabled = overlay != null || selectedTab != MainTab.LESSON) {
        val currentOverlay = overlay
        when {
            currentOverlay != null && currentOverlay.startsWith("quiz:") -> {
                val chapterId = currentOverlay.removePrefix("quiz:")
                overlay = if (quizReturnsToLesson) null else "chapter:$chapterId"
            }
            currentOverlay != null -> overlay = null
            else -> currentTab = MainTab.LESSON.name
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Cream,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (overlay == null) {
                MwalimuBottomBar(
                    selected = selectedTab,
                    onSelect = { tab ->
                        currentTab = tab.name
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
                animationSpec = tween(durationMillis = 220),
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
                        onBack = { overlay = null },
                        onStartQuiz = {
                            quizReturnsToLesson = false
                            overlay = "quiz:$chapterId"
                        },
                    )
                }

                target.startsWith("quiz:") -> {
                    val chapterId = target.removePrefix("quiz:")
                    val chapter = displayedChapters.firstOrNull { it.id == chapterId }
                    QuizScreen(
                        chapter = chapter,
                        onBack = {
                            overlay = if (quizReturnsToLesson) null else "chapter:$chapterId"
                        },
                        onCompleted = { score, total ->
                            chapter?.let { onQuizCompleted(it.id, score, total) }
                        },
                    )
                }

                target == MainTab.LESSON.name -> LessonScreen(
                    chapters = displayedChapters,
                    tutorSession = tutorSession,
                    voice = voice,
                    studentName = studentName,
                    onOpenChapter = { overlay = "chapter:$it" },
                    onStartQuiz = {
                        quizReturnsToLesson = true
                        overlay = "quiz:$it"
                    },
                )
                target == MainTab.TUTOR.name -> TutorScreen(
                    controller = tutorSession,
                    voice = voice,
                )
                target == MainTab.LIBRARY.name -> LibraryScreen(
                    chapters = displayedChapters,
                    onOpenChapter = { overlay = "chapter:$it" },
                )
                target == MainTab.PROGRESS.name -> ProgressScreen(
                    chapters = displayedChapters,
                    progress = progress,
                )
                else -> LessonScreen(
                    chapters = displayedChapters,
                    tutorSession = tutorSession,
                    voice = voice,
                    studentName = studentName,
                    onOpenChapter = { overlay = "chapter:$it" },
                    onStartQuiz = {
                        quizReturnsToLesson = true
                        overlay = "quiz:$it"
                    },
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
                .clip(RoundedCornerShape(26.dp))
                .background(ForestDeep)
                .padding(5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            MainTab.entries.forEach { tab ->
                val active = tab == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(21.dp))
                        .background(if (active) Sun else Color.Transparent)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    NavIcon(
                        tab = tab,
                        tint = if (active) ForestDeep else White.copy(alpha = 0.62f),
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                        color = if (active) ForestDeep else White.copy(alpha = 0.62f),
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
        MainTab.LESSON -> MicGlyph(
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        MainTab.TUTOR -> ChatBubbleGlyph(
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        MainTab.LIBRARY -> BookGlyph(
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        MainTab.PROGRESS -> ChartGlyph(
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
    }
}
