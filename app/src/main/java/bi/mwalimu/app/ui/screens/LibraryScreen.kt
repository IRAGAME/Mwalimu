package bi.mwalimu.app.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import bi.mwalimu.app.ui.components.BackGlyph
import bi.mwalimu.app.ui.components.ChapterRowCard
import bi.mwalimu.app.ui.components.EmptyState
import bi.mwalimu.app.ui.components.MwalimuCard
import bi.mwalimu.app.ui.components.Pill
import bi.mwalimu.app.ui.components.RoundIconButton
import bi.mwalimu.app.ui.components.SearchGlyph
import bi.mwalimu.app.content.CHAPTER_COMPLETION_THRESHOLD
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.CreamDark
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.White

private val filters = listOf("Tous", "En cours", "À découvrir", "Terminés")

@Composable
fun LibraryScreen(
    chapters: List<DemoChapter>,
    onOpenChapter: (String) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Tous") }
    val levelLabel = chapters.firstOrNull()?.level ?: "7e année fondamentale"
    val subjectLabels = chapters.map { chapter -> chapter.subjectLabel }.distinct()
    val subjectSummary = when (subjectLabels.size) {
        0 -> "7e année fondamentale"
        1 -> subjectLabels.first()
        else -> "${subjectLabels.size} matières"
    }
    val lessonLabel = if (chapters.size == 1) "1 leçon" else "${chapters.size} leçons"

    val filtered = chapters.filter { chapter ->
        val matchesQuery = query.isBlank() ||
            chapter.title.contains(query, ignoreCase = true) ||
            chapter.summary.contains(query, ignoreCase = true) ||
            chapter.shortTitle.contains(query, ignoreCase = true) ||
            chapter.subjectLabel.contains(query, ignoreCase = true)
        val matchesFilter = when (filter) {
            "En cours" -> chapter.progress > 0f &&
                chapter.progress < CHAPTER_COMPLETION_THRESHOLD
            "À découvrir" -> chapter.progress <= 0f
            "Terminés" -> chapter.progress >= CHAPTER_COMPLETION_THRESHOLD
            else -> true
        }
        matchesQuery && matchesFilter
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                RoundIconButton(
                    onClick = onBack,
                    background = White,
                    contentDescription = "Retour",
                ) {
                    BackGlyph(tint = Ink, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Bibliothèque",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Ink,
                )
                Text(
                    text = "$subjectSummary • $levelLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
            }
            Pill(
                text = lessonLabel,
                background = ForestSoft,
                contentColor = Forest,
            )
        }

        SearchField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        Spacer(Modifier.height(12.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) {
            items(filters) { item ->
                FilterPill(
                    text = item,
                    selected = filter == item,
                    onClick = { filter = item },
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                MwalimuCard(
                    containerColor = SunSoft,
                    contentPadding = 14.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "📚", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Contenu embarqué hors ligne",
                                style = MaterialTheme.typography.titleMedium,
                                color = Ink,
                            )
                            Text(
                                text = if (chapters.size == 1) {
                                    "1 leçon de ${subjectLabels.firstOrNull()?.lowercase() ?: "cours"}, disponible hors ligne."
                                } else {
                                    "${chapters.size} leçons dans ${subjectLabels.size} matières, disponibles hors ligne."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        Pill(
                            text = "DRAFT",
                            background = White.copy(alpha = 0.7f),
                            contentColor = Forest,
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        emoji = "🔎",
                        title = "Aucun cours trouvé",
                        message = "Essaie un autre mot-clé ou change de filtre.",
                    )
                }
            } else {
                items(filtered, key = { it.id }) { chapter ->
                    ChapterRowCard(
                        chapter = chapter,
                        onClick = { onOpenChapter(chapter.id) },
                    )
                }
            }

            item {
                MwalimuCard(
                    containerColor = CreamDark,
                    contentPadding = 14.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "⏳", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "8e et 9e année fondamentale",
                                style = MaterialTheme.typography.titleMedium,
                                color = Ink,
                            )
                            Text(
                                text = "Les leçons de ces niveaux seront ajoutées après le MVP 7e.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                        Pill(
                            text = "À VENIR",
                            background = White.copy(alpha = 0.7f),
                            contentColor = Muted,
                        )
                    }
                }
            }

            item {
                MwalimuCard(
                    containerColor = ForestSoft,
                    contentPadding = 14.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "📥", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Tout est déjà là",
                                style = MaterialTheme.typography.titleMedium,
                                color = Forest,
                            )
                            Text(
                                text = "Tes cours restent accessibles sans connexion internet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Muted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(White)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SearchGlyph(tint = Muted)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink),
            cursorBrush = SolidColor(Forest),
            decorationBox = { innerTextField ->
                Box {
                    if (value.isBlank()) {
                        Text(
                            text = "Rechercher un chapitre…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Muted.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
        if (value.isNotEmpty()) {
            Text(
                text = "Effacer",
                style = MaterialTheme.typography.labelMedium,
                color = Forest,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onValueChange("") }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) White else Muted,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Forest else White)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    )
}
