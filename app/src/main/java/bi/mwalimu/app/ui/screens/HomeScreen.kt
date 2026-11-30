package bi.mwalimu.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.mwalimu.app.content.CHAPTER_COMPLETION_THRESHOLD
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.data.model.LearningStats
import bi.mwalimu.app.ui.components.BellGlyph
import bi.mwalimu.app.ui.components.BookGlyph
import bi.mwalimu.app.ui.components.CalendarGlyph
import bi.mwalimu.app.ui.components.ChartGlyph
import bi.mwalimu.app.ui.components.ChatBubbleGlyph
import bi.mwalimu.app.ui.components.MicGlyph
import bi.mwalimu.app.ui.components.MwalimuAvatar
import bi.mwalimu.app.ui.components.PlayGlyph
import bi.mwalimu.app.ui.components.RepeatGlyph
import bi.mwalimu.app.ui.theme.Clay
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Outline
import bi.mwalimu.app.ui.theme.Success
import bi.mwalimu.app.ui.theme.SuccessSoft
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.White
import android.widget.Toast

@Composable
fun HomeScreen(
    chapters: List<DemoChapter>,
    stats: LearningStats,
    studentName: String,
    dailyGoalMinutes: Int,
    onStartLesson: (String) -> Unit,
    onOpenTutor: () -> Unit,
    onOpenProgramme: () -> Unit,
    onOpenEvaluation: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit,
    onSpeakWelcome: () -> Unit,
    onStartQuiz: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val featured = chapters.firstOrNull { it.progress > 0f && it.progress < CHAPTER_COMPLETION_THRESHOLD }
        ?: chapters.firstOrNull { it.progress < CHAPTER_COMPLETION_THRESHOLD }
        ?: chapters.firstOrNull()
    val displayName = studentName.trim().ifBlank { "élève" }
    val totalChapters = chapters.size.coerceAtLeast(1)
    val completedChapters = chapters.count { it.progress >= CHAPTER_COMPLETION_THRESHOLD }
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HomeHeader(
                studentName = displayName,
                onOpenSettings = onOpenSettings,
                onNotifications = {
                    Toast.makeText(
                        context,
                        "Aucune nouvelle notification.",
                        Toast.LENGTH_SHORT,
                    ).show()
                },
            )
        }

        item {
            TeacherHero()
        }

        item {
            LessonMessageCard(
                studentName = displayName,
                featured = featured,
            )
        }

        item {
            HomeActionRow(
                onRepeat = onSpeakWelcome,
                onStart = {
                    featured?.let { onStartLesson(it.id) } ?: onOpenProgramme()
                },
                onMicro = onOpenTutor,
                onText = onOpenTutor,
            )
        }

        item {
            HomeStatsRow(
                stats = stats,
                completedChapters = completedChapters,
                totalChapters = totalChapters,
                dailyGoalMinutes = dailyGoalMinutes,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickAccessCard(
                    title = "Bibliothèque",
                    subtitle = "${chapters.size} leçon${if (chapters.size > 1) "s" else ""} locale${if (chapters.size > 1) "s" else ""}",
                    background = ForestSoft,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenLibrary,
                ) {
                    BookGlyph(tint = Forest, modifier = Modifier.size(22.dp))
                }
                QuickAccessCard(
                    title = "Mes progrès",
                    subtitle = "Scores, série et badges",
                    background = SunSoft,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenProgress,
                ) {
                    ChartGlyph(tint = Clay, modifier = Modifier.size(22.dp))
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                HomeQuickLink(
                    label = "Programme",
                    tint = Forest,
                    background = White,
                    borderColor = Outline,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenProgramme,
                )
                HomeQuickLink(
                    label = "Évaluation",
                    tint = Forest,
                    background = White,
                    borderColor = Outline,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenEvaluation,
                )
                if (featured != null) {
                    HomeQuickLink(
                        label = "Quiz rapide",
                        tint = Clay,
                        background = SunSoft,
                        borderColor = SunSoft,
                        modifier = Modifier.weight(1f),
                        onClick = { onStartQuiz(featured.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    studentName: String,
    onOpenSettings: () -> Unit,
    onNotifications: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "Bonjour, $studentName 👋",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Prêt à apprendre aujourd’hui ?",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HeaderIconButton(
            description = "Notifications",
            onClick = onNotifications,
        ) {
            BellGlyph(tint = Ink, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(7.dp))
        HeaderIconButton(
            description = "Réglages",
            onClick = onOpenSettings,
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
private fun HeaderIconButton(
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .shadow(2.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(White)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun TeacherHero() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(208.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFEFF6FF), Color(0xFFECFDF5)),
                )
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                color = Forest.copy(alpha = 0.08f),
                radius = size.width * 0.34f,
                center = Offset(size.width * 0.08f, size.height * 0.14f),
            )
            drawCircle(
                color = Success.copy(alpha = 0.12f),
                radius = size.width * 0.28f,
                center = Offset(size.width * 0.92f, size.height * 0.85f),
            )
            drawCircle(
                color = White.copy(alpha = 0.55f),
                radius = size.width * 0.18f,
                center = Offset(size.width * 0.8f, size.height * 0.2f),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MwalimuAvatar(size = 122.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "MWALIMU",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Ink,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(White.copy(alpha = 0.75f))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(Success)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Disponible",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                    color = Muted,
                )
            }
        }
    }
}

@Composable
private fun LessonMessageCard(
    studentName: String,
    featured: DemoChapter?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(White)
            .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChatBubbleGlyph(tint = Forest, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = "MESSAGE DU JOUR",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = Muted,
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Success)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "En ligne",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = Success,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Bonjour $studentName !",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = Ink,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = if (featured != null) {
                "C’est un plaisir de te retrouver. Aujourd’hui, nous allons travailler sur « ${featured.title} »."
            } else {
                "C’est un plaisir de te retrouver. Ton programme local est prêt."
            },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 15.sp),
            color = Muted,
        )
        featured?.contentNotice?.let { notice ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = notice,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = Clay,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(SunSoft)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun HomeActionRow(
    onRepeat: () -> Unit,
    onStart: () -> Unit,
    onMicro: () -> Unit,
    onText: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        HomeActionButton(
            label = "Répéter",
            primary = false,
            onClick = onRepeat,
            modifier = Modifier.weight(1f),
        ) {
            RepeatGlyph(tint = Muted, modifier = Modifier.size(21.dp))
        }
        HomeActionButton(
            label = "Démarrer",
            primary = true,
            onClick = onStart,
            modifier = Modifier.weight(1f),
        ) {
            PlayGlyph(tint = White, modifier = Modifier.size(21.dp))
        }
        HomeActionButton(
            label = "Micro",
            primary = false,
            onClick = onMicro,
            modifier = Modifier.weight(1f),
        ) {
            MicGlyph(tint = Muted, modifier = Modifier.size(21.dp))
        }
        HomeActionButton(
            label = "Texte",
            primary = false,
            onClick = onText,
            modifier = Modifier.weight(1f),
        ) {
            ChatBubbleGlyph(tint = Muted, modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun HomeActionButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .then(
                    if (primary) Modifier.shadow(4.dp, RoundedCornerShape(12.dp))
                    else Modifier
                )
                .clip(RoundedCornerShape(12.dp))
                .background(if (primary) Forest else White)
                .then(
                    if (primary) Modifier else Modifier.border(
                        width = 1.dp,
                        color = Outline,
                        shape = RoundedCornerShape(12.dp),
                    )
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                fontWeight = if (primary) FontWeight.Bold else FontWeight.Normal,
            ),
            color = Muted,
            maxLines = 1,
        )
    }
}

@Composable
private fun HomeStatsRow(
    stats: LearningStats,
    completedChapters: Int,
    totalChapters: Int,
    dailyGoalMinutes: Int,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            HomeStatTile(
                label = "Cours",
                value = "$completedChapters/$totalChapters",
                tint = Forest,
                background = ForestSoft,
                modifier = Modifier.weight(1f),
            ) {
                BookGlyph(tint = Forest, modifier = Modifier.size(16.dp))
            }
            HomeStatTile(
                label = "Série",
                value = "${stats.streakDays} j",
                tint = Clay,
                background = SunSoft,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = "🔥", fontSize = 14.sp)
            }
            HomeStatTile(
                label = "Étude",
                value = "${stats.studyMinutes} min",
                tint = Success,
                background = SuccessSoft,
                modifier = Modifier.weight(1f),
            ) {
                CalendarGlyph(tint = Success, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = "Objectif quotidien : $dailyGoalMinutes min",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
            color = Muted,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HomeStatTile(
    label: String,
    value: String,
    tint: Color,
    background: Color,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .shadow(2.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(White)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(background),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(Modifier.width(5.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = Muted,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = tint,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HomeQuickLink(
    label: String,
    tint: Color,
    background: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        ),
        color = tint,
        textAlign = TextAlign.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
    )
}

@Composable
private fun QuickAccessCard(
    title: String,
    subtitle: String,
    background: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(White.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            icon()
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
