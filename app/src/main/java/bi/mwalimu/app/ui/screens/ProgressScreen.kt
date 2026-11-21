package bi.mwalimu.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.mwalimu.app.ui.components.IconBubble
import bi.mwalimu.app.ui.components.MwalimuCard
import bi.mwalimu.app.ui.components.MwalimuProgressBar
import bi.mwalimu.app.ui.components.Pill
import bi.mwalimu.app.ui.components.RoundIconButton
import bi.mwalimu.app.ui.components.SectionHeader
import bi.mwalimu.app.ui.components.StatCard
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.data.ProgressRepository
import bi.mwalimu.app.data.SettingsRepository
import bi.mwalimu.app.data.maxPercentageByChapter
import bi.mwalimu.app.data.model.LearningStats
import bi.mwalimu.app.data.model.QuizAttempt
import bi.mwalimu.app.ui.theme.Clay
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.ErrorRed
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Outline
import bi.mwalimu.app.ui.theme.Sky
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.White
import java.util.Calendar

private val weekdayLabels = listOf("D", "L", "M", "M", "J", "V", "S")
private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

@Composable
fun ProgressScreen(
    chapters: List<DemoChapter>,
    progress: ProgressRepository,
    modifier: Modifier = Modifier,
) {
    var showSettings by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf(LearningStats()) }
    var attempts by remember { mutableStateOf<List<QuizAttempt>>(emptyList()) }
    val revision by progress.revision.collectAsState()
    val context = LocalContext.current
    val settings = remember(context) { SettingsRepository(context) }
    val activity = remember(context) { context.findActivity() }

    LaunchedEffect(progress, revision) {
        stats = progress.stats()
        attempts = progress.attempts()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Progrès",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Ink,
                    )
                    Text(
                        text = "Continue, tu es sur la bonne voie.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                    )
                }
                RoundIconButton(
                    onClick = { showSettings = true },
                    background = White,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Réglages",
                        tint = Ink,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatCard(
                    value = "${stats.streakDays} j",
                    label = "Série",
                    emoji = "🔥",
                    modifier = Modifier.weight(1f),
                    accent = Clay,
                )
                StatCard(
                    value = "${stats.averagePercentage} %",
                    label = "Moyenne",
                    emoji = "🎯",
                    modifier = Modifier.weight(1f),
                    accent = Forest,
                )
                StatCard(
                    value = "${stats.attempts}",
                    label = "Quiz",
                    emoji = "🧠",
                    modifier = Modifier.weight(1f),
                    accent = Sky,
                )
            }
        }

        item {
            WeeklyChartCard(attempts = attempts)
        }

        item {
            SectionHeader(title = "Maîtrise par chapitre")
        }

        item {
            MwalimuCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    chapters.forEach { chapter ->
                        MasteryRow(
                            chapter = chapter,
                            percentage = chapterPercentage(chapter.id, attempts),
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Tes badges")
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AchievementBadge(
                    emoji = "🔥",
                    title = "7 jours",
                    subtitle = if (stats.streakDays >= 7) "Débloqué" else "À venir",
                    background = SunSoft,
                    modifier = Modifier.weight(1f),
                )
                AchievementBadge(
                    emoji = "🎯",
                    title = "10 quiz",
                    subtitle = if (stats.attempts >= 10) "Débloqué" else "À venir",
                    background = ForestSoft,
                    modifier = Modifier.weight(1f),
                )
                AchievementBadge(
                    emoji = "🏆",
                    title = "100 %",
                    subtitle = if (attempts.any { it.percentage >= 100 }) "Débloqué" else "À venir",
                    background = Cream,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            MwalimuCard(
                containerColor = ForestSoft,
                contentPadding = 16.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(
                        emoji = "🔒",
                        background = White.copy(alpha = 0.72f),
                        size = 46.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Espace parent",
                            style = MaterialTheme.typography.titleMedium,
                            color = Forest,
                        )
                        Text(
                            text = "Temps d'écran, objectif et réglages.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Muted,
                        )
                    }
                    Pill(
                        text = "Bientôt",
                        background = White.copy(alpha = 0.72f),
                        contentColor = Forest,
                    )
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            settings = settings,
            onDismiss = { showSettings = false },
            onRequestReset = { showResetConfirm = true },
            onSaved = { activity?.recreate() },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Réinitialiser le profil ?") },
            text = {
                Text(
                    "Le prénom, le niveau et l’objectif quotidien seront effacés. " +
                        "La progression des cours et les scores restent conservés.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        settings.resetProfile()
                        showResetConfirm = false
                        showSettings = false
                        activity?.recreate()
                    },
                ) {
                    Text("Réinitialiser", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text("Annuler", color = Muted)
                }
            },
        )
    }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun WeeklyChartCard(attempts: List<QuizAttempt>) {
    val (labels, values) = weeklyActivity(attempts)
    MwalimuCard(contentPadding = 16.dp) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Activité récente",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                    Text(
                        text = "${attempts.size} quiz enregistrés localement",
                        style = MaterialTheme.typography.labelMedium,
                        color = Muted,
                    )
                }
                Pill(
                    text = "Local",
                    background = ForestSoft,
                    contentColor = Forest,
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                labels.forEachIndexed { index, label ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier.height(88.dp),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height((values[index] * 88).dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        if (index == labels.lastIndex) Forest else ForestSoft
                                    )
                            )
                        }
                        Spacer(Modifier.height(7.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (index == labels.lastIndex) Forest else Muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MasteryRow(
    chapter: DemoChapter,
    percentage: Int,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBubble(
            emoji = chapter.emoji,
            background = chapter.accentSoft,
            size = 38.dp,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = chapter.shortTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$percentage %",
                    style = MaterialTheme.typography.labelMedium,
                    color = chapter.accent,
                )
            }
            Spacer(Modifier.height(5.dp))
            MwalimuProgressBar(
                progress = percentage / 100f,
                height = 5.dp,
                color = chapter.accent,
                trackColor = chapter.accentSoft,
            )
        }
    }
}

private fun chapterPercentage(chapterId: String, attempts: List<QuizAttempt>): Int =
    attempts.maxPercentageByChapter()[chapterId] ?: 0

private fun weeklyActivity(attempts: List<QuizAttempt>): Pair<List<String>, List<Float>> {
    val calendar = Calendar.getInstance()
    val labels = (6 downTo 0).map { offset ->
        val day = (calendar.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -offset)
        }
        weekdayLabels[day.get(Calendar.DAY_OF_WEEK) - 1]
    }
    val today = calendar.apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val counts = (6 downTo 0).map { offset ->
        val start = today - offset * DAY_MILLIS
        attempts.count { attempt -> attempt.createdAt in start until start + DAY_MILLIS }
    }
    val max = counts.maxOrNull() ?: 0
    val values = if (max == 0) {
        List(7) { 0f }
    } else {
        counts.map { count -> count.toFloat() / max.toFloat() }
    }
    return labels to values
}

@Composable
private fun AchievementBadge(
    emoji: String,
    title: String,
    subtitle: String,
    background: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(White.copy(alpha = 0.66f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = emoji, fontSize = 20.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = Ink,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = Muted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SettingsDialog(
    settings: SettingsRepository,
    onDismiss: () -> Unit,
    onRequestReset: () -> Unit,
    onSaved: () -> Unit,
) {
    val profile = remember { settings.profile() }
    var name by remember { mutableStateOf(profile.name) }
    var dailyGoal by remember { mutableStateOf(profile.dailyGoalMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Réglages",
                style = MaterialTheme.typography.titleLarge,
                color = Ink,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Prénom ou pseudonyme") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Forest,
                        unfocusedBorderColor = Outline,
                        cursorColor = Forest,
                        focusedTextColor = Ink,
                        unfocusedTextColor = Ink,
                    ),
                )
                SettingRow(label = "Niveau", value = profile.level)
                Text(
                    text = "Objectif quotidien",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                listOf(10, 15, 20, 30, 45, 60).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { minutes ->
                            GoalChoice(
                                minutes = minutes,
                                selected = dailyGoal == minutes,
                                onClick = { dailyGoal = minutes },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                SettingRow(label = "Professeur", value = profile.teacherName)
                SettingRow(label = "Voix", value = profile.teacherVoice)
                SettingRow(label = "Langue", value = "Français")
                SettingRow(label = "Mode hors ligne", value = "Toujours")
                TextButton(
                    onClick = onRequestReset,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = "Réinitialiser le profil", color = ErrorRed)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    settings.saveStudent(name, profile.level)
                    settings.setDailyGoal(dailyGoal)
                    onDismiss()
                    onSaved()
                },
                enabled = name.isNotBlank(),
            ) {
                Text(text = "Enregistrer", color = Forest)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Fermer", color = Muted)
            }
        },
    )
}

@Composable
private fun GoalChoice(
    minutes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Forest else White)
            .border(1.dp, if (selected) Forest else Outline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$minutes min",
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) White else Ink,
        )
    }
}

@Composable
private fun SettingRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = Ink,
        )
    }
}
