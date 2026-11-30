package bi.mwalimu.app.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.mwalimu.app.content.CHAPTER_COMPLETION_THRESHOLD
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.ui.components.BookGlyph
import bi.mwalimu.app.ui.components.ChartGlyph
import bi.mwalimu.app.ui.components.IconBubble
import bi.mwalimu.app.ui.components.MwalimuProgressBar
import bi.mwalimu.app.ui.components.ProgressRing
import bi.mwalimu.app.ui.components.SearchGlyph
import bi.mwalimu.app.ui.theme.Clay
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestDeep
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Outline
import bi.mwalimu.app.ui.theme.Success
import bi.mwalimu.app.ui.theme.SuccessSoft
import bi.mwalimu.app.ui.theme.Sun
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.White
import kotlin.math.roundToInt

private val programmeFilters = listOf(
    "Tous",
    "En cours",
    "Terminés",
    "Non commencés",
    "Entrepreneuriat",
    "Français",
)

@Composable
fun ProgrammeScreen(
    chapters: List<DemoChapter>,
    studentName: String,
    dailyGoalMinutes: Int,
    todayStudyMinutes: Int,
    onOpenChapter: (String) -> Unit,
    onStartLesson: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Tous") }
    val searchFocusRequester = remember { FocusRequester() }
    val displayName = studentName.trim().ifBlank { "élève" }
    val featured = chapters.firstOrNull { it.progress < CHAPTER_COMPLETION_THRESHOLD }
        ?: chapters.maxByOrNull { it.progress }
        ?: chapters.firstOrNull()
    val completed = chapters.count { it.progress >= CHAPTER_COMPLETION_THRESHOLD }
    val remaining = (chapters.size - completed).coerceAtLeast(0)
    val globalProgress = if (chapters.isEmpty()) 0 else {
        (chapters.sumOf { it.progress.toDouble() } * 100.0 / chapters.size).roundToInt()
    }

    val filtered = chapters.filter { chapter ->
        val status = chapterStatus(chapter)
        val matchesQuery = query.isBlank() ||
            chapter.title.contains(query, ignoreCase = true) ||
            chapter.summary.contains(query, ignoreCase = true) ||
            chapter.subjectLabel.contains(query, ignoreCase = true)
        val matchesFilter = when (filter) {
            "En cours" -> status == "En cours"
            "Terminés" -> status == "Terminé"
            "Non commencés" -> status == "À commencer"
            "Entrepreneuriat", "Français" -> chapter.subjectLabel == filter
            else -> true
        }
        matchesQuery && matchesFilter
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Programme",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Ink,
                    )
                    Text(
                        text = "Tout ton parcours, hors ligne.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = Muted,
                    )
                }
                ProgrammeHeaderButton(
                    description = "Rechercher",
                    onClick = { searchFocusRequester.requestFocus() },
                ) {
                    SearchGlyph(tint = Ink, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(6.dp))
                ProgrammeHeaderButton(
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

        item {
            Column {
                Text(
                    text = "Bonjour, $displayName 👋",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Ink,
                )
                Text(
                    text = "Continue ton apprentissage.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = Muted,
                )
            }
        }

        item {
            ProgrammeProgressCard(
                globalProgress = globalProgress,
                completed = completed,
                remaining = remaining,
            )
        }

        if (featured != null) {
            item {
                ResumeCard(
                    chapter = featured,
                    onContinue = { onStartLesson(featured.id) },
                )
            }
        }

        item {
            SearchBox(
                value = query,
                onValueChange = { query = it },
                focusRequester = searchFocusRequester,
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(programmeFilters, key = { it }) { item ->
                    ProgrammeFilterChip(
                        label = item,
                        selected = filter == item,
                        onClick = { filter = item },
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Mes cours",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Ink,
                    )
                    Text(
                        text = "${filtered.size} cours disponible${if (filtered.size > 1) "s" else ""}",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = Muted,
                    )
                }
                Text(
                    text = "Tout voir",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Forest,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            filter = "Tous"
                            query = ""
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyProgrammeState()
            }
        } else {
            items(filtered, key = { it.id }) { chapter ->
                ProgrammeCourseCard(
                    chapter = chapter,
                    onOpen = { onOpenChapter(chapter.id) },
                    onStart = { onStartLesson(chapter.id) },
                )
            }
        }

        item {
            DailyGoalCard(
                studentName = displayName,
                dailyGoalMinutes = dailyGoalMinutes,
                todayStudyMinutes = todayStudyMinutes,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ProgrammeQuickLink(
                    title = "Bibliothèque",
                    subtitle = "Toutes les leçons",
                    background = ForestSoft,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenLibrary,
                ) {
                    BookGlyph(tint = Forest, modifier = Modifier.size(20.dp))
                }
                ProgrammeQuickLink(
                    title = "Mes progrès",
                    subtitle = "Scores et série",
                    background = SunSoft,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenProgress,
                ) {
                    ChartGlyph(tint = Clay, modifier = Modifier.size(20.dp))
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(White)
                    .border(1.dp, Outline, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Cream),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "🔒", fontSize = 16.sp)
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "8e et 9e année",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                        color = Ink,
                    )
                    Text(
                        text = "À venir dans une prochaine version.",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = Muted,
                    )
                }
                Text(
                    text = "Bientôt",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = Muted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Cream)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ProgrammeHeaderButton(
    description: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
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
private fun ProgrammeProgressCard(
    globalProgress: Int,
    completed: Int,
    remaining: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF2563EB), Color(0xFF1D4ED8), Color(0xFF1E40AF)),
                )
            )
            .padding(horizontal = 14.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "TA PROGRESSION",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = Color(0xFFBFDBFE),
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Un bel élan,\ncontinue !",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 18.sp,
                ),
                color = White,
            )
            Spacer(Modifier.height(9.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressMetric(value = "$completed", label = "Terminés")
                Box(
                    Modifier
                        .padding(horizontal = 9.dp)
                        .width(1.dp)
                        .height(23.dp)
                        .background(White.copy(alpha = 0.3f))
                )
                ProgressMetric(value = "$remaining", label = "Restants")
            }
        }
        ProgressRing(
            progress = globalProgress / 100f,
            size = 78.dp,
            strokeWidth = 6.dp,
            trackColor = Color(0xFF2558CF),
            progressColor = White,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$globalProgress%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = White,
                )
                Text(
                    text = "Global",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                    color = Color(0xFFDBEAFE),
                )
            }
        }
    }
}

@Composable
private fun ProgressMetric(value: String, label: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = White,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
            color = Color(0xFFBFDBFE),
        )
    }
}

@Composable
private fun ResumeCard(
    chapter: DemoChapter,
    onContinue: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(3.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(White)
            .border(1.dp, ForestSoft, RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(ForestSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = chapter.emoji, fontSize = 20.sp)
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "REPRENDRE TON DERNIER COURS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                ),
                color = Forest,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = chapter.subjectLabel,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Ink,
            )
            Text(
                text = chapter.title,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Continuer  →",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = White,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Forest)
                    .clickable(onClick = onContinue)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun SearchBox(
    value: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(White)
            .border(1.dp, Outline, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(tint = Color(0xFF94A3B8), modifier = Modifier.size(19.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp)
                .focusRequester(focusRequester),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodySmall.copy(
                fontSize = 11.sp,
                color = Ink,
            ),
            cursorBrush = SolidColor(Forest),
            decorationBox = { innerTextField ->
                Box {
                    if (value.isBlank()) {
                        Text(
                            text = "Rechercher un cours…",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = Color(0xFF94A3B8),
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

@Composable
private fun ProgrammeFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
        ),
        color = if (selected) White else Muted,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Forest else White)
            .border(
                width = 1.dp,
                color = if (selected) Forest else Outline,
                shape = RoundedCornerShape(50),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}

@Composable
private fun ProgrammeCourseCard(
    chapter: DemoChapter,
    onOpen: () -> Unit,
    onStart: () -> Unit,
) {
    val status = chapterStatus(chapter)
    val statusColor = when (status) {
        "Terminé" -> Success
        "En cours" -> Forest
        else -> Muted
    }
    val statusBackground = when (status) {
        "Terminé" -> SuccessSoft
        "En cours" -> ForestSoft
        else -> Cream
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(17.dp))
            .clip(RoundedCornerShape(17.dp))
            .background(White)
            .clickable(onClick = onOpen)
            .padding(11.dp),
        verticalAlignment = Alignment.Top,
    ) {
        IconBubble(
            emoji = chapter.emoji,
            background = chapter.accentSoft,
            size = 40.dp,
        )
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = chapter.subjectLabel.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    ),
                    color = Forest,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = statusColor,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(statusBackground)
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = chapter.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = chapter.summary,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "◷ ${chapter.duration}  ·  ${chapter.questions.size} questions",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = Muted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${(chapter.progress * 100).roundToInt()} %",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = Muted,
                )
            }
            Spacer(Modifier.height(4.dp))
            MwalimuProgressBar(
                progress = chapter.progress,
                height = 4.dp,
                color = Forest,
                trackColor = Outline,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = when (status) {
                    "Terminé" -> "Revoir"
                    "À commencer" -> "Commencer"
                    else -> "Continuer  →"
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = White,
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(Forest)
                    .clickable(onClick = onStart)
                    .padding(horizontal = 11.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun DailyGoalCard(
    studentName: String,
    dailyGoalMinutes: Int,
    todayStudyMinutes: Int,
) {
    val remaining = (dailyGoalMinutes - todayStudyMinutes).coerceAtLeast(0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(White)
            .border(1.dp, SuccessSoft, RoundedCornerShape(16.dp))
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = "🔥", fontSize = 20.sp, modifier = Modifier.width(32.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Objectif du jour",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = Muted,
            )
            Text(
                text = if (remaining == 0) {
                    "Objectif atteint, $studentName !"
                } else {
                    "Encore $remaining minutes, $studentName !"
                },
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = "$todayStudyMinutes\n/ $dailyGoalMinutes min",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = Success,
            lineHeight = 11.sp,
        )
    }
}

@Composable
private fun ProgrammeQuickLink(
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

@Composable
private fun EmptyProgrammeState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(White)
            .border(1.dp, Outline, RoundedCornerShape(18.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "🔎", fontSize = 26.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Aucun cours trouvé",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
            color = Ink,
        )
        Text(
            text = "Essaie un autre mot-clé ou un autre filtre.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = Muted,
        )
    }
}

private fun chapterStatus(chapter: DemoChapter): String = when {
    chapter.progress >= CHAPTER_COMPLETION_THRESHOLD -> "Terminé"
    chapter.progress > 0f -> "En cours"
    else -> "À commencer"
}
