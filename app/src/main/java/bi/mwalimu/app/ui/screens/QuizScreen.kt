package bi.mwalimu.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.mwalimu.app.ui.components.BackGlyph
import bi.mwalimu.app.ui.components.EmptyState
import bi.mwalimu.app.ui.components.IconBubble
import bi.mwalimu.app.ui.components.MwalimuCard
import bi.mwalimu.app.ui.components.MwalimuProgressBar
import bi.mwalimu.app.ui.components.Pill
import bi.mwalimu.app.ui.components.ProgressRing
import bi.mwalimu.app.ui.components.RoundIconButton
import bi.mwalimu.app.content.DemoChapter
import bi.mwalimu.app.content.DemoQuestion
import bi.mwalimu.app.content.QuizAnswerEvaluator
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.ErrorRed
import bi.mwalimu.app.ui.theme.ErrorSoft
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Success
import bi.mwalimu.app.ui.theme.SuccessSoft
import bi.mwalimu.app.ui.theme.Sun
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.White

private val optionLetters = listOf("A", "B", "C", "D")

@Composable
fun QuizScreen(
    chapter: DemoChapter?,
    onBack: () -> Unit,
    onCompleted: (score: Int, total: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var index by remember(chapter?.id) { mutableStateOf(0) }
    var selected by remember(chapter?.id) { mutableStateOf<Int?>(null) }
    var checked by remember(chapter?.id) { mutableStateOf(false) }
    var score by remember(chapter?.id) { mutableStateOf(0) }
    var finished by remember(chapter?.id) { mutableStateOf(false) }
    var resultRecorded by remember(chapter?.id) { mutableStateOf(false) }
    val evaluator = remember { QuizAnswerEvaluator() }

    LaunchedEffect(finished, chapter?.id) {
        if (finished && !resultRecorded && chapter != null) {
            resultRecorded = true
            onCompleted(score, chapter.questions.size)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Cream)
            .statusBarsPadding(),
    ) {
        if (chapter == null || chapter.questions.isEmpty()) {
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
                Text(
                    text = "Quiz",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                )
            }
            EmptyState(
                emoji = "🎯",
                title = "Quiz indisponible",
                message = "Ce chapitre n'a pas encore de questions.",
                modifier = Modifier.weight(1f),
            )
            return@Column
        }

        val total = chapter.questions.size
        val question = chapter.questions[index]
        val evaluation = remember(question, selected) {
            selected?.let { choice -> evaluator.evaluate(question, choice) }
        }
        val isCorrect = evaluation?.correct == true
        val percentage = if (total == 0) 0 else (score * 100) / total

        if (finished) {
            QuizResult(
                chapter = chapter,
                score = score,
                total = total,
                percentage = percentage,
                onRevoir = onBack,
                onRecommencer = {
                    index = 0
                    selected = null
                    checked = false
                    score = 0
                    finished = false
                    resultRecorded = false
                },
            )
            return@Column
        }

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
                    text = chapter.shortTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = Muted,
                )
                Text(
                    text = "Question ${index + 1} sur $total",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink,
                )
            }
            Pill(
                text = "Score $score",
                background = ForestSoft,
                contentColor = Forest,
            )
        }

        MwalimuProgressBar(
            progress = (index + 1).toFloat() / total.toFloat(),
            modifier = Modifier.padding(horizontal = 20.dp),
            height = 7.dp,
            color = chapter.accent,
            trackColor = chapter.accentSoft,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                MwalimuCard(
                    containerColor = chapter.accentSoft,
                    contentPadding = 18.dp,
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(
                                emoji = chapter.emoji,
                                background = White.copy(alpha = 0.7f),
                                size = 40.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Question ${index + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = chapter.accent,
                            )
                        }
                        Spacer(Modifier.height(13.dp))
                        Text(
                            text = question.prompt,
                            style = MaterialTheme.typography.titleLarge,
                            color = Ink,
                        )
                    }
                }
            }

            items(question.options.size) { optionIndex ->
                AnswerOption(
                    letter = optionLetters.getOrElse(optionIndex) { "${optionIndex + 1}" },
                    text = question.options[optionIndex],
                    selected = selected == optionIndex,
                    checked = checked,
                    correct = optionIndex == question.correctIndex,
                    accent = chapter.accent,
                    onClick = {
                        if (!checked) selected = optionIndex
                    },
                )
            }

            if (checked) {
                item {
                    AnswerExplanation(
                        question = question,
                        correct = isCorrect,
                    )
                }
            }
        }

        Button(
            onClick = {
                when {
                    !checked -> {
                        if (selected != null) {
                            checked = true
                            if (isCorrect) score += 1
                        }
                    }
                    index < total - 1 -> {
                        index += 1
                        selected = null
                        checked = false
                    }
                    else -> finished = true
                }
            },
            enabled = checked || selected != null,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .height(54.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Forest,
                contentColor = White,
                disabledContainerColor = ForestSoft,
                disabledContentColor = Muted,
            ),
        ) {
            Text(
                text = when {
                    !checked -> "Vérifier ma réponse"
                    index < total - 1 -> "Question suivante"
                    else -> "Voir mon résultat"
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun AnswerOption(
    letter: String,
    text: String,
    selected: Boolean,
    checked: Boolean,
    correct: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val background = when {
        checked && correct -> SuccessSoft
        checked && selected && !correct -> ErrorSoft
        selected -> accent.copy(alpha = 0.14f)
        else -> White
    }
    val border = when {
        checked && correct -> Success
        checked && selected && !correct -> ErrorRed
        selected -> accent
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(background)
            .border(1.5.dp, border, RoundedCornerShape(16.dp))
            .clickable(enabled = !checked, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(
                    when {
                        checked && correct -> Success
                        checked && selected && !correct -> ErrorRed
                        selected -> accent
                        else -> Cream
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = letter,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected || (checked && correct)) White else Muted,
            )
        }
        Spacer(Modifier.width(11.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = Ink,
            modifier = Modifier.weight(1f),
        )
        if (checked && correct) {
            Text(
                text = "✓",
                style = MaterialTheme.typography.titleMedium,
                color = Success,
            )
        } else if (checked && selected) {
            Text(
                text = "✕",
                style = MaterialTheme.typography.titleMedium,
                color = ErrorRed,
            )
        }
    }
}

@Composable
private fun AnswerExplanation(
    question: DemoQuestion,
    correct: Boolean,
) {
    MwalimuCard(
        containerColor = if (correct) SuccessSoft else ErrorSoft,
        contentPadding = 16.dp,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconBubble(
                emoji = if (correct) "🎉" else "💡",
                background = White.copy(alpha = 0.7f),
                size = 40.dp,
            )
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (correct) "Bonne réponse !" else "Pas tout à fait",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (correct) Success else ErrorRed,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = question.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                )
            }
        }
    }
}

@Composable
private fun QuizResult(
    chapter: DemoChapter,
    score: Int,
    total: Int,
    percentage: Int,
    onRevoir: () -> Unit,
    onRecommencer: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconBubble(
            emoji = if (percentage >= 80) "🏆" else if (percentage >= 50) "🌟" else "💪",
            background = SunSoft,
            size = 74.dp,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = when {
                percentage >= 80 -> "Excellent travail !"
                percentage >= 50 -> "Bien joué !"
                else -> "Continue comme ça !"
            },
            style = MaterialTheme.typography.headlineMedium,
            color = Ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = "Tu as terminé le quiz de ${chapter.shortTitle}.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        ProgressRing(
            progress = if (total == 0) 0f else score.toFloat() / total.toFloat(),
            size = 150.dp,
            strokeWidth = 12.dp,
            trackColor = ForestSoft,
            progressColor = Forest,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$score/$total",
                    style = MaterialTheme.typography.displaySmall,
                    color = Forest,
                )
                Text(
                    text = "bonnes réponses",
                    style = MaterialTheme.typography.labelMedium,
                    color = Muted,
                )
            }
        }
        Spacer(Modifier.height(26.dp))
        Button(
            onClick = onRevoir,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Forest,
                contentColor = White,
            ),
        ) {
            Text(
                text = "Revoir le cours",
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onRecommencer,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(17.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ForestSoft,
                contentColor = Forest,
            ),
        ) {
            Text(
                text = "Recommencer",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
