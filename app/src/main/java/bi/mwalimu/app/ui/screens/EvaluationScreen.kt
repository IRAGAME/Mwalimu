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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.mwalimu.app.content.CHAPTER_COMPLETION_PERCENT
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.data.maxPercentageByChapter
import bi.mwalimu.app.data.model.QuizAttempt
import bi.mwalimu.app.ui.components.IconBubble
import bi.mwalimu.app.ui.components.MwalimuProgressBar
import bi.mwalimu.app.ui.components.SearchGlyph
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Outline
import bi.mwalimu.app.ui.theme.Success
import bi.mwalimu.app.ui.theme.SuccessSoft
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.Violet
import bi.mwalimu.app.ui.theme.VioletSoft
import bi.mwalimu.app.ui.theme.White
import kotlin.math.roundToInt

private val evaluationFilters = listOf("Tous", "Non commencés", "Terminés", "Favoris")

@Composable
fun EvaluationScreen(
    chapters: List<DemoChapter>,
    attempts: List<QuizAttempt>,
    onStartQuiz: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Tous") }
    var favorites by remember { mutableStateOf(setOf<String>()) }
    val bestByChapter = attempts.maxPercentageByChapter()
    val featured = chapters.firstOrNull { it.questions.isNotEmpty() }

    val visible = chapters.filter { chapter ->
        val best = bestByChapter[chapter.id]
        val matchesQuery = query.isBlank() ||
            chapter.title.contains(query, ignoreCase = true) ||
            chapter.subjectLabel.contains(query, ignoreCase = true)
        val matchesFilter = when (filter) {
            "Non commencés" -> best == null
            "Terminés" -> best != null && best >= CHAPTER_COMPLETION_PERCENT
            "Favoris" -> chapter.id in favorites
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
                        text = "Évaluation",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Ink,
                    )
                    Text(
                        text = "Teste tes connaissances, sans pression.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = Muted,
                    )
                }
                EvaluationHeaderButton(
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

        if (featured != null) {
            item {
                FeaturedQuizCard(
                    chapter = featured,
                    bestScore = bestByChapter[featured.id],
                    onStart = { onStartQuiz(featured.id) },
                )
            }
        }

        item {
            EvaluationSearchBox(
                value = query,
                onValueChange = { query = it },
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(evaluationFilters, key = { it }) { item ->
                    EvaluationFilterChip(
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
                        text = "Quiz disponibles",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                        color = Ink,
                    )
                    Text(
                        text = "${visible.size} évaluation${if (visible.size > 1) "s" else ""} hors ligne",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = Muted,
                    )
                }
                Text(
                    text = "● Hors ligne",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = Success,
                )
            }
        }

        if (visible.isEmpty()) {
            item {
                EmptyEvaluationState()
            }
        } else {
            items(visible, key = { it.id }) { chapter ->
                EvaluationQuizCard(
                    chapter = chapter,
                    bestScore = bestByChapter[chapter.id],
                    favorite = chapter.id in favorites,
                    onToggleFavorite = {
                        favorites = if (chapter.id in favorites) {
                            favorites - chapter.id
                        } else {
                            favorites + chapter.id
                        }
                    },
                    onStart = { onStartQuiz(chapter.id) },
                )
            }
        }
    }
}

@Composable
private fun EvaluationHeaderButton(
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
private fun FeaturedQuizCard(
    chapter: DemoChapter,
    bestScore: Int?,
    onStart: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(7.dp, RoundedCornerShape(19.dp))
            .clip(RoundedCornerShape(19.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF2563EB), Color(0xFF1D4ED8), Color(0xFF1E40AF)),
                )
            )
            .padding(13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(25.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = "ϟ", fontSize = 15.sp, color = Color(0xFFFEF3C7))
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = "QUIZ DISPONIBLE",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = Color(0xFFDBEAFE),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (bestScore == null) "À faire" else "Meilleur : $bestScore %",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = White,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(White.copy(alpha = 0.18f))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (bestScore == null) {
                "Teste ce que tu as appris"
            } else {
                "Continue ton entraînement"
            },
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = White,
        )
        Text(
            text = "${chapter.subjectLabel} · ${chapter.title}",
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
            color = Color(0xFFBFDBFE),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "${chapter.questions.size} questions  ·  ${chapter.duration}",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = Color(0xFFDBEAFE),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (bestScore == null) "Commencer  →" else "Reprendre  →",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = Color(0xFF1D4ED8),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(White)
                    .clickable(onClick = onStart)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun EvaluationSearchBox(
    value: String,
    onValueChange: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(43.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(White)
            .border(1.dp, Outline, RoundedCornerShape(15.dp))
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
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
                            text = "Rechercher un quiz…",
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
private fun EvaluationFilterChip(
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
            .padding(horizontal = 11.dp, vertical = 8.dp),
    )
}

@Composable
private fun EvaluationQuizCard(
    chapter: DemoChapter,
    bestScore: Int?,
    favorite: Boolean,
    onToggleFavorite: () -> Unit,
    onStart: () -> Unit,
) {
    val status = when {
        bestScore == null -> "Non commencé"
        bestScore >= CHAPTER_COMPLETION_PERCENT -> "Terminé"
        else -> "À revoir"
    }
    val iconTint = when (status) {
        "Terminé" -> Success
        "Non commencé" -> Violet
        else -> Forest
    }
    val iconBackground = when (status) {
        "Terminé" -> SuccessSoft
        "Non commencé" -> VioletSoft
        else -> ForestSoft
    }
    val difficulty = difficultyOf(chapter)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(17.dp))
            .clip(RoundedCornerShape(17.dp))
            .background(White)
            .clickable(onClick = onStart)
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        IconBubble(
            emoji = chapter.emoji,
            background = iconBackground,
            size = 36.dp,
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = chapter.subjectLabel.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                        ),
                        color = Forest,
                    )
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
                }
                Text(
                    text = if (favorite) "♥" else "♡",
                    fontSize = 15.sp,
                    color = if (favorite) Color(0xFFEF4444) else Color(0xFFCBD5E1),
                    modifier = Modifier
                        .size(23.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (favorite) Color(0xFFFFF1F2) else Cream)
                        .clickable(onClick = onToggleFavorite)
                        .padding(top = 1.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "◷ ${chapter.questions.size} questions     ◷ ${chapter.duration}",
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                color = Muted,
            )
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = difficulty,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = when (difficulty) {
                        "Facile" -> Success
                        "Avancé" -> Violet
                        else -> Color(0xFFB45309)
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            when (difficulty) {
                                "Facile" -> SuccessSoft
                                "Avancé" -> VioletSoft
                                else -> SunSoft
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
                Spacer(Modifier.width(5.dp))
                if (bestScore != null) {
                    Text(
                        text = "✓ Meilleur score : $bestScore %",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Success,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Text(
                    text = when (status) {
                        "Terminé" -> "Recommencer"
                        "À revoir" -> "Revoir"
                        else -> "Commencer"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Forest)
                        .clickable(onClick = onStart)
                        .padding(horizontal = 11.dp, vertical = 10.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            MwalimuProgressBar(
                progress = (bestScore ?: 0) / 100f,
                height = 3.dp,
                color = iconTint,
                trackColor = Outline,
            )
        }
    }
}

@Composable
private fun EmptyEvaluationState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(White)
            .border(1.dp, Outline, RoundedCornerShape(17.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "📝", fontSize = 26.sp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Aucun quiz trouvé",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp),
            color = Ink,
        )
        Text(
            text = "Modifie ta recherche ou choisis un autre filtre.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = Muted,
        )
    }
}

private fun difficultyOf(chapter: DemoChapter): String {
    val average = chapter.questions
        .map { it.difficulty.coerceIn(1, 3) }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?: 1.0
    return when {
        average <= 1.5 -> "Facile"
        average <= 2.3 -> "Intermédiaire"
        else -> "Avancé"
    }
}
