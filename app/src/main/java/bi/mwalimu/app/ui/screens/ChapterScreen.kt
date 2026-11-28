package bi.mwalimu.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bi.mwalimu.app.ui.components.BackGlyph
import bi.mwalimu.app.ui.components.EmptyState
import bi.mwalimu.app.ui.components.IconBubble
import bi.mwalimu.app.ui.components.MwalimuCard
import bi.mwalimu.app.ui.components.MwalimuProgressBar
import bi.mwalimu.app.ui.components.Pill
import bi.mwalimu.app.ui.components.PlayGlyph
import bi.mwalimu.app.ui.components.RoundIconButton
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.ui.theme.Clay
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Sun
import bi.mwalimu.app.ui.theme.White

private val tabs = listOf("Cours", "Exemple", "Quiz")

@Composable
fun ChapterScreen(
    chapter: DemoChapter?,
    chapterNumber: Int,
    onBack: () -> Unit,
    onStartLesson: () -> Unit,
    onStartQuiz: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(
                onClick = onBack,
                background = White,
                contentDescription = "Retour",
            ) {
                BackGlyph(tint = Ink)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (chapter == null) "Cours" else "Chapitre $chapterNumber",
                    style = MaterialTheme.typography.labelMedium,
                    color = Muted,
                )
                Text(
                    text = chapter?.shortTitle ?: "Introuvable",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (chapter != null) {
                Pill(
                    text = "${chapter.questions.size} questions",
                    background = White,
                    contentColor = Muted,
                )
            }
        }

        if (chapter == null) {
            EmptyState(
                emoji = "📘",
                title = "Chapitre introuvable",
                message = "Reviens à la bibliothèque pour choisir un cours.",
                modifier = Modifier.weight(1f),
            )
            return@Column
        }

        var selectedTab by remember { mutableStateOf(0) }
        var expandedSections by remember { mutableStateOf(setOf(0)) }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                ChapterHero(
                    chapter = chapter,
                    onStartLesson = onStartLesson,
                )
            }

            item {
                SegmentedTabs(
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                )
            }

            when (selectedTab) {
                0 -> {
                    items(chapter.sections.size) { index ->
                        val section = chapter.sections[index]
                        val isExpanded = index in expandedSections
                        MwalimuCard(
                            onClick = {
                                expandedSections = if (isExpanded) {
                                    expandedSections - index
                                } else {
                                    expandedSections + index
                                }
                            },
                            contentPadding = 16.dp,
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(chapter.accentSoft),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = chapter.accent,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = section.heading,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Ink,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = if (isExpanded) "−" else "+",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = chapter.accent,
                                        )
                                    }
                                    AnimatedVisibility(visible = isExpanded) {
                                        Text(
                                            text = section.body,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Muted,
                                            modifier = Modifier.padding(top = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        KeyPointsCard(chapter = chapter)
                    }
                }

                1 -> {
                    item {
                        ExampleCard(chapter = chapter)
                    }
                }

                else -> {
                    item {
                        QuizPreviewCard(chapter = chapter)
                    }
                }
            }
        }

        Button(
            onClick = onStartQuiz,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .height(54.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Forest,
                contentColor = White,
            ),
        ) {
            PlayGlyph(tint = White, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Faire le quiz • ${chapter.questions.size} questions",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun ChapterHero(
    chapter: DemoChapter,
    onStartLesson: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(chapter.accentSoft)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconBubble(
                emoji = chapter.emoji,
                background = White.copy(alpha = 0.72f),
                size = 58.dp,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Pill(
                    text = "${chapter.level.substringBefore(' ').uppercase()} • " +
                        chapter.subjectLabel.uppercase(),
                    background = White.copy(alpha = 0.6f),
                    contentColor = chapter.accent,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = chapter.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                chapter.contentNotice?.let { notice ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.labelSmall,
                        color = Clay,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MwalimuProgressBar(
                        progress = chapter.progress,
                        modifier = Modifier.weight(1f),
                        height = 6.dp,
                        color = chapter.accent,
                        trackColor = White.copy(alpha = 0.72f),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${(chapter.progress * 100).toInt()} %",
                        style = MaterialTheme.typography.labelMedium,
                        color = chapter.accent,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(White.copy(alpha = 0.86f))
                        .clickable(onClick = onStartLesson)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayGlyph(tint = chapter.accent, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Écouter la leçon",
                        style = MaterialTheme.typography.labelMedium,
                        color = chapter.accent,
                    )
                }
            }
        }
    }
}

@Composable
private fun SegmentedTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(White)
            .padding(4.dp),
    ) {
        tabs.forEachIndexed { index, label ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (selected == index) Forest else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected == index) White else Muted,
                )
            }
        }
    }
}

@Composable
private fun KeyPointsCard(chapter: DemoChapter) {
    MwalimuCard(
        containerColor = ForestSoft,
        contentPadding = 16.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "À retenir",
                style = MaterialTheme.typography.titleMedium,
                color = Forest,
            )
            chapter.keyPoints.forEach { point ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(Forest),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "✓",
                            style = MaterialTheme.typography.labelMedium,
                            color = White,
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = point,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ExampleCard(chapter: DemoChapter) {
    MwalimuCard(contentPadding = 18.dp) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBubble(
                    emoji = "✏️",
                    background = Sun.copy(alpha = 0.18f),
                    size = 42.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Exemple guidé",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                    Text(
                        text = "Pas à pas",
                        style = MaterialTheme.typography.labelMedium,
                        color = Muted,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = chapter.example.statement,
                style = MaterialTheme.typography.bodyLarge,
                color = Ink,
            )
            Spacer(Modifier.height(16.dp))
            chapter.example.steps.forEachIndexed { index, step ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(ForestSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Forest,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Muted,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 2.dp),
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(chapter.accentSoft)
                    .padding(14.dp),
            ) {
                Column {
                    Text(
                        text = "Réponse",
                        style = MaterialTheme.typography.labelMedium,
                        color = chapter.accent,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = chapter.example.answer,
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuizPreviewCard(chapter: DemoChapter) {
    MwalimuCard(contentPadding = 18.dp) {
        Column {
            IconBubble(
                emoji = "🎯",
                background = chapter.accentSoft,
                size = 52.dp,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Teste ce que tu as compris",
                style = MaterialTheme.typography.titleLarge,
                color = Ink,
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = "Chaque réponse est expliquée pour t'aider à progresser.",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(
                    text = "${chapter.questions.size} questions",
                    background = chapter.accentSoft,
                    contentColor = chapter.accent,
                )
                Pill(
                    text = "~4 min",
                    background = chapter.accentSoft,
                    contentColor = chapter.accent,
                )
                Pill(
                    text = "Corrigé",
                    background = chapter.accentSoft,
                    contentColor = chapter.accent,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Utilise le bouton ci-dessous pour commencer.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
    }
}
