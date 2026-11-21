package bi.mwalimu.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.mwalimu.app.ui.components.ChapterRowCard
import bi.mwalimu.app.ui.components.IconBubble
import bi.mwalimu.app.ui.components.MiniChapterCard
import bi.mwalimu.app.ui.components.MwalimuCard
import bi.mwalimu.app.ui.components.MwalimuProgressBar
import bi.mwalimu.app.ui.components.Pill
import bi.mwalimu.app.ui.components.PlayGlyph
import bi.mwalimu.app.ui.components.ProgressRing
import bi.mwalimu.app.ui.components.QuickActionCard
import bi.mwalimu.app.ui.components.SectionHeader
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.ui.theme.Clay
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestDeep
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Sun
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.White

@Composable
fun HomeScreen(
    chapters: List<DemoChapter>,
    onOpenTutor: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenChapter: (String) -> Unit,
    onStartQuiz: (String) -> Unit,
    onOpenProgress: () -> Unit,
    modifier: Modifier = Modifier,
    studentName: String = "",
) {
    val featured = chapters.firstOrNull()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            HomeHeader(
                onOpenProgress = onOpenProgress,
                studentName = studentName,
            )
        }

        item {
            DailyGoalCard(
                featured = featured,
                onContinue = { featured?.let { onOpenChapter(it.id) } },
                onOpenLibrary = onOpenLibrary,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QuickActionCard(
                    emoji = "🎙️",
                    title = "Parler à MWALIMU",
                    subtitle = "Pose ta question",
                    background = SunSoft,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenTutor,
                )
                QuickActionCard(
                    emoji = "🎯",
                    title = "Quiz rapide",
                    subtitle = "5 questions",
                    background = ForestSoft,
                    modifier = Modifier.weight(1f),
                    onClick = { featured?.let { onStartQuiz(it.id) } },
                )
            }
        }

        item {
            SectionHeader(
                title = "Reprendre",
                action = "Tout voir",
                onAction = onOpenLibrary,
            )
        }

        item {
            featured?.let {
                ChapterRowCard(
                    chapter = it,
                    onClick = { onOpenChapter(it.id) },
                )
            }
        }

        item {
            SectionHeader(title = "Ton parcours")
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 8.dp),
            ) {
                items(chapters, key = { it.id }) { chapter ->
                    MiniChapterCard(
                        chapter = chapter,
                        onClick = { onOpenChapter(chapter.id) },
                    )
                }
            }
        }

        item {
            TipCard()
        }
    }
}

@Composable
private fun HomeHeader(
    onOpenProgress: () -> Unit,
    studentName: String,
) {
    val displayName = studentName.trim()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = if (displayName.isBlank()) "Bonjour" else "Bonjour, $displayName",
                style = MaterialTheme.typography.headlineMedium,
                color = Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "On progresse aujourd'hui ?",
                style = MaterialTheme.typography.bodyMedium,
                color = Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(SunSoft)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "🔥", fontSize = 12.sp)
            Spacer(Modifier.width(4.dp))
            Text(
                text = "7 j",
                style = MaterialTheme.typography.labelMedium,
                color = Clay,
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Forest)
                .clickable(onClick = onOpenProgress),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                style = MaterialTheme.typography.titleMedium,
                color = White,
            )
        }
    }
}

@Composable
private fun DailyGoalCard(
    featured: DemoChapter?,
    onContinue: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(ForestDeep, Forest, Color(0xFF1B6A47)),
                )
            )
            .padding(21.dp),
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.width * 0.5f,
                center = Offset(size.width * 0.94f, size.height * 0.08f),
            )
            drawCircle(
                color = Sun.copy(alpha = 0.12f),
                radius = size.width * 0.26f,
                center = Offset(size.width * 0.88f, size.height * 0.92f),
            )
        }
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pill(
                    text = "OBJECTIF DU JOUR",
                    background = White.copy(alpha = 0.12f),
                    contentColor = Sun,
                )
                Text(
                    text = "Série de 7 jours",
                    style = MaterialTheme.typography.labelMedium,
                    color = White.copy(alpha = 0.72f),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "15 min d'entrepreneuriat",
                        style = MaterialTheme.typography.headlineMedium,
                        color = White,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Encore 3 min pour terminer ta série.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = White.copy(alpha = 0.72f),
                    )
                }
                Spacer(Modifier.width(12.dp))
                ProgressRing(
                    progress = 0.8f,
                    size = 82.dp,
                    strokeWidth = 8.dp,
                    trackColor = White.copy(alpha = 0.15f),
                    progressColor = Sun,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "12",
                            style = MaterialTheme.typography.titleLarge,
                            color = White,
                        )
                        Text(
                            text = "sur 15 min",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp),
                            color = White.copy(alpha = 0.62f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            MwalimuProgressBar(
                progress = 0.8f,
                height = 6.dp,
                color = Sun,
                trackColor = White.copy(alpha = 0.15f),
            )
            Spacer(Modifier.height(17.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = onContinue,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = White,
                        contentColor = ForestDeep,
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    PlayGlyph(tint = ForestDeep, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = if (featured == null) "Commencer" else "Continuer",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                TextButton(
                    onClick = onOpenLibrary,
                    colors = ButtonDefaults.textButtonColors(contentColor = White),
                ) {
                    Text(
                        text = "Mon plan",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun TipCard() {
    MwalimuCard(
        containerColor = SunSoft,
        contentPadding = 16.dp,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconBubble(
                emoji = "💡",
                background = White.copy(alpha = 0.72f),
                size = 44.dp,
            )
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Le savais-tu ?",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Pour comparer 2/3 et 3/5, multiplie en croix : 2 × 5 = 10 et 3 × 3 = 9. Donc 2/3 est plus grand.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
            }
        }
    }
}
