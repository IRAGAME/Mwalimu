package bi.mwalimu.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.mwalimu.app.data.model.StudentProfile
import bi.mwalimu.app.ui.theme.Cream
import bi.mwalimu.app.ui.theme.Forest
import bi.mwalimu.app.ui.theme.ForestDeep
import bi.mwalimu.app.ui.theme.ForestSoft
import bi.mwalimu.app.ui.theme.Ink
import bi.mwalimu.app.ui.theme.Muted
import bi.mwalimu.app.ui.theme.Outline
import bi.mwalimu.app.ui.theme.Success
import bi.mwalimu.app.ui.theme.SuccessSoft
import bi.mwalimu.app.ui.theme.SunSoft
import bi.mwalimu.app.ui.theme.White

private const val LEVEL_7E = "7e année fondamentale"
private const val TEACHER_NAME = "MWALIMU"
private const val TEACHER_VOICE = "Voix locale"

private data class WelcomeSlide(
    val eyebrow: String,
    val title: String,
    val description: String,
    val emoji: String,
)

private data class SchoolLevel(
    val label: String,
    val available: Boolean,
    val note: String,
)

private data class GoalOption(
    val minutes: Int,
    val subtitle: String,
    val icon: String,
)

private data class VoiceOption(
    val title: String,
    val subtitle: String,
    val enabled: Boolean,
)

private enum class Step {
    WELCOME,
    PROFILE,
    TEACHER,
    GOAL,
    SUMMARY,
}

private val welcomeSlides = listOf(
    WelcomeSlide(
        eyebrow = "APPRENDS PARTOUT",
        title = "Bienvenue sur\nMWALIMU",
        description = "Ton professeur t'accompagne partout, même sans Internet.",
        emoji = "🏫",
    ),
    WelcomeSlide(
        eyebrow = "UNE QUESTION ?",
        title = "Pose toutes\ntes questions",
        description = "Écris ou parle naturellement. MWALIMU t'aide à comprendre chaque leçon.",
        emoji = "💬",
    ),
    WelcomeSlide(
        eyebrow = "AVANCE À TON RYTHME",
        title = "Progresse\nchaque jour",
        description = "Suis tes cours, passe des évaluations et vois tes progrès.",
        emoji = "📈",
    ),
)

private val schoolLevels = listOf(
    SchoolLevel(LEVEL_7E, available = true, note = "Disponible"),
    SchoolLevel("8e année fondamentale", available = false, note = "À venir"),
    SchoolLevel("9e année fondamentale", available = false, note = "À venir"),
)

private val goals = listOf(
    GoalOption(10, "Un petit pas chaque jour", "☕"),
    GoalOption(20, "Un rythme tout en douceur", "▤"),
    GoalOption(30, "Idéal pour bien progresser", "ϟ"),
    GoalOption(45, "Pour aller plus loin", "◉"),
    GoalOption(60, "Un vrai défi quotidien", "➤"),
)

private val voiceOptions = listOf(
    VoiceOption(
        title = "Voix locale de MWALIMU",
        subtitle = "Douce, lente et claire, sans Internet",
        enabled = true,
    ),
    VoiceOption(
        title = "Autres voix",
        subtitle = "Ajoutées après validation",
        enabled = false,
    ),
)

data class OnboardingDraft(
    val name: String,
    val level: String,
    val dailyGoalMinutes: Int,
    val teacherName: String = TEACHER_NAME,
    val teacherVoice: String = TEACHER_VOICE,
)

/**
 * Parcours de création du profil de l'élève.
 *
 * Le design reprend la hiérarchie du prototype frontend, mais reste branché
 * sur les préférences locales et sur les capacités réelles du projet.
 */
@Composable
fun OnboardingFlow(
    initialProfile: StudentProfile,
    onComplete: (OnboardingDraft) -> Unit,
    modifier: Modifier = Modifier,
    onPreviewVoice: () -> Unit = {},
) {
    var stepName by rememberSaveable { mutableStateOf(Step.WELCOME.name) }
    val step = Step.valueOf(stepName)
    var welcomePage by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(initialProfile.name) }
    var level by rememberSaveable { mutableStateOf(LEVEL_7E) }
    var dailyGoal by rememberSaveable {
        mutableIntStateOf(
            initialProfile.dailyGoalMinutes.takeIf { value -> goals.any { it.minutes == value } }
                ?: 20,
        )
    }
    val focusManager = LocalFocusManager.current

    fun goTo(next: Step) {
        focusManager.clearFocus()
        stepName = next.name
    }

    fun goBack() {
        when (step) {
            Step.WELCOME -> if (welcomePage > 0) welcomePage -= 1
            Step.PROFILE -> goTo(Step.WELCOME)
            Step.TEACHER -> goTo(Step.PROFILE)
            Step.GOAL -> goTo(Step.TEACHER)
            Step.SUMMARY -> goTo(Step.GOAL)
        }
    }

    BackHandler(enabled = step != Step.WELCOME || welcomePage > 0) {
        goBack()
    }

    Box(modifier = modifier.fillMaxSize().background(Cream)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            BrandHeader()
            Crossfade(
                targetState = "${step.name}-$welcomePage",
                animationSpec = tween(durationMillis = 220),
                label = "onboarding-step",
            ) { target ->
                when {
                    target.startsWith(Step.WELCOME.name) -> {
                        val targetPage = target.substringAfter('-').toIntOrNull()
                            ?.coerceIn(welcomeSlides.indices)
                            ?: 0
                        WelcomePage(
                            slide = welcomeSlides[targetPage],
                            page = targetPage,
                            onContinue = {
                                if (targetPage < welcomeSlides.lastIndex) {
                                    welcomePage = targetPage + 1
                                } else {
                                    goTo(Step.PROFILE)
                                }
                            },
                            onSkip = { goTo(Step.PROFILE) },
                        )
                    }

                    target.startsWith(Step.PROFILE.name) -> ProfilePage(
                        name = name,
                        onNameChange = { name = it },
                        level = level,
                        onLevelChange = { level = it },
                        focusManager = focusManager,
                        onBack = ::goBack,
                        onContinue = { goTo(Step.TEACHER) },
                    )

                    target.startsWith(Step.TEACHER.name) -> TeacherPage(
                        onBack = ::goBack,
                        onContinue = { goTo(Step.GOAL) },
                        onPreviewVoice = onPreviewVoice,
                    )

                    target.startsWith(Step.GOAL.name) -> GoalPage(
                        dailyGoal = dailyGoal,
                        onDailyGoalChange = { dailyGoal = it },
                        name = name,
                        level = level,
                        onBack = ::goBack,
                        onContinue = { goTo(Step.SUMMARY) },
                    )

                    else -> SummaryPage(
                        name = name,
                        level = level,
                        dailyGoal = dailyGoal,
                        onBack = ::goBack,
                        onComplete = {
                            onComplete(
                                OnboardingDraft(
                                    name = name.trim(),
                                    level = level,
                                    dailyGoalMinutes = dailyGoal,
                                ),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Forest),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "✦",
                color = White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = "MWALIMU",
            style = MaterialTheme.typography.titleMedium,
            color = Ink,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
        )
    }
}

@Composable
private fun WelcomePage(
    slide: WelcomeSlide,
    page: Int,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OnboardingHero(
            emoji = slide.emoji,
            page = page,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 230.dp),
        )
        Text(
            text = slide.eyebrow,
            style = MaterialTheme.typography.labelMedium,
            color = Forest,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = slide.title,
            style = MaterialTheme.typography.displaySmall,
            color = Ink,
            textAlign = TextAlign.Center,
            lineHeight = 34.sp,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = slide.description,
            style = MaterialTheme.typography.bodyLarge,
            color = Muted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        PageIndicators(page = page, count = welcomeSlides.size)
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            label = if (page == welcomeSlides.lastIndex) "Commencer" else "Continuer",
            onClick = onContinue,
        )
        if (page < welcomeSlides.lastIndex) {
            TextButton(onClick = onSkip) {
                Text(
                    text = "Passer",
                    style = MaterialTheme.typography.labelLarge,
                    color = Muted,
                )
            }
        } else {
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun OnboardingHero(
    emoji: String,
    page: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.semantics {
            contentDescription = "Illustration de l'étape ${page + 1} sur ${welcomeSlides.size}"
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(228.dp)
                .clip(CircleShape)
                .background(ForestSoft),
        )
        Box(
            modifier = Modifier
                .padding(start = 150.dp, bottom = 120.dp)
                .size(86.dp)
                .clip(CircleShape)
                .background(SuccessSoft),
        )
        Box(
            modifier = Modifier
                .padding(end = 170.dp, top = 150.dp)
                .size(58.dp)
                .clip(CircleShape)
                .background(SunSoft),
        )
        Text(text = emoji, fontSize = 84.sp)
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 38.dp, bottom = 20.dp)
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(White),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "✦", color = Success, fontSize = 18.sp)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 30.dp, top = 18.dp)
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(White),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "Aa", color = Forest, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PageIndicators(page: Int, count: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .height(7.dp)
                    .width(if (index == page) 24.dp else 7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (index == page) Forest else Outline),
            )
        }
    }
}

@Composable
private fun ProfilePage(
    name: String,
    onNameChange: (String) -> Unit,
    level: String,
    onLevelChange: (String) -> Unit,
    focusManager: FocusManager,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    StepPage(
        step = 2,
        title = "Votre profil",
        onBack = onBack,
        primaryLabel = "Continuer",
        primaryEnabled = name.isNotBlank(),
        onPrimary = {
            focusManager.clearFocus()
            onContinue()
        },
    ) {
        Text(
            text = "Parle-nous de toi",
            style = MaterialTheme.typography.headlineMedium,
            color = Ink,
        )
        Text(
            text = "Ces informations servent à personnaliser ton apprentissage.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Prénom ou pseudonyme",
            style = MaterialTheme.typography.labelLarge,
            color = Ink,
        )
        Spacer(Modifier.height(7.dp))
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("Ex. : Aline", color = Muted)
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Forest,
                unfocusedBorderColor = Outline,
                focusedContainerColor = White,
                unfocusedContainerColor = White,
                cursorColor = Forest,
                focusedTextColor = Ink,
                unfocusedTextColor = Ink,
            ),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Niveau scolaire",
            style = MaterialTheme.typography.labelLarge,
            color = Ink,
        )
        Spacer(Modifier.height(7.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            schoolLevels.forEach { option ->
                LevelCard(
                    option = option,
                    selected = level == option.label,
                    onClick = { onLevelChange(option.label) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        InfoCard(
            icon = "🔒",
            message = "Tes informations restent privées sur cet appareil.",
        )
        if (name.isBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Saisis ton prénom ou un pseudonyme pour continuer.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
    }
}

@Composable
private fun LevelCard(
    option: SchoolLevel,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = when {
        selected -> Forest
        option.available -> Outline
        else -> Outline.copy(alpha = 0.7f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) ForestSoft else White)
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(enabled = option.available, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = option.label,
                style = MaterialTheme.typography.titleMedium,
                color = if (option.available) Ink else Muted,
            )
            Text(
                text = option.note,
                style = MaterialTheme.typography.bodySmall,
                color = if (option.available) Muted else Muted.copy(alpha = 0.7f),
            )
        }
        SelectionMark(selected = selected, enabled = option.available)
    }
}

@Composable
private fun TeacherPage(
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onPreviewVoice: () -> Unit,
) {
    StepPage(
        step = 3,
        title = "Votre enseignant",
        onBack = onBack,
        primaryLabel = "Continuer",
        onPrimary = onContinue,
    ) {
        Text(
            text = "Choisis ton professeur",
            style = MaterialTheme.typography.headlineMedium,
            color = Ink,
        )
        Text(
            text = "Tu pourras modifier ce choix plus tard.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TeacherCard(
                name = "MWALIMU",
                description = "Calme · Encourageant",
                selected = true,
                enabled = true,
                modifier = Modifier.weight(1f),
                onClick = {},
            )
            TeacherCard(
                name = "Amina",
                description = "Bientôt disponible",
                selected = false,
                enabled = false,
                modifier = Modifier.weight(1f),
                onClick = {},
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Choisis une voix",
            style = MaterialTheme.typography.titleMedium,
            color = Ink,
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            voiceOptions.forEach { option ->
                VoiceRow(
                    option = option,
                    selected = option.title.startsWith("Voix locale"),
                    onPreview = onPreviewVoice,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        InfoCard(
            icon = "🔊",
            message = "La voix est générée sur l'appareil, sans Internet.",
        )
    }
}

@Composable
private fun TeacherCard(
    name: String,
    description: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) ForestSoft else White)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) Forest else Outline,
                RoundedCornerShape(18.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(if (enabled) Forest else Outline),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (name == "MWALIMU") "M" else "A",
                style = MaterialTheme.typography.headlineMedium,
                color = White,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) Ink else Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun VoiceRow(
    option: VoiceOption,
    selected: Boolean,
    onPreview: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) ForestSoft else White)
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) Forest else Outline,
                RoundedCornerShape(14.dp),
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (option.enabled) White else Cream),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "♫", color = if (option.enabled) Forest else Muted, fontSize = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = option.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (option.enabled) Ink else Muted,
            )
            Text(
                text = option.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Muted,
            )
        }
        if (option.enabled) {
            TextButton(onClick = onPreview) {
                Text(
                    text = "▶",
                    style = MaterialTheme.typography.titleMedium,
                    color = Forest,
                )
            }
        }
        SelectionMark(selected = selected, enabled = option.enabled)
    }
}

@Composable
private fun GoalPage(
    dailyGoal: Int,
    onDailyGoalChange: (Int) -> Unit,
    name: String,
    level: String,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    StepPage(
        step = 4,
        title = "Votre objectif",
        onBack = onBack,
        primaryLabel = "Voir mon récapitulatif",
        onPrimary = onContinue,
    ) {
        Text(
            text = "Quel est ton objectif quotidien ?",
            style = MaterialTheme.typography.headlineMedium,
            color = Ink,
        )
        Text(
            text = "Choisis le temps que tu souhaites consacrer chaque jour à tes études.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            goals.take(3).forEach { option ->
                GoalCard(
                    option = option,
                    selected = dailyGoal == option.minutes,
                    onClick = { onDailyGoalChange(option.minutes) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            goals.drop(3).forEach { option ->
                GoalCard(
                    option = option,
                    selected = dailyGoal == option.minutes,
                    onClick = { onDailyGoalChange(option.minutes) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        SummaryCard(
            name = name,
            level = level,
            dailyGoal = dailyGoal,
        )
    }
}

@Composable
private fun GoalCard(
    option: GoalOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(116.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) Forest else White)
            .border(
                if (selected) 1.dp else 1.dp,
                if (selected) Forest else Outline,
                RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) ForestDeep else ForestSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = option.icon,
                color = if (selected) White else Forest,
                fontSize = 16.sp,
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = "${option.minutes} min",
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) White else Ink,
            maxLines = 1,
        )
        Text(
            text = option.subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
            color = if (selected) White.copy(alpha = 0.85f) else Muted,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SummaryPage(
    name: String,
    level: String,
    dailyGoal: Int,
    onBack: () -> Unit,
    onComplete: () -> Unit,
) {
    StepPage(
        step = 4,
        title = "Récapitulatif",
        onBack = onBack,
        primaryLabel = "Commencer l’aventure 🚀",
        onPrimary = onComplete,
    ) {
        Text(
            text = "Tout est prêt",
            style = MaterialTheme.typography.headlineMedium,
            color = Ink,
        )
        Text(
            text = "Vérifie les informations de ton profil avant de commencer.",
            style = MaterialTheme.typography.bodyMedium,
            color = Muted,
        )
        Spacer(Modifier.height(20.dp))
        SummaryCard(
            name = name,
            level = level,
            dailyGoal = dailyGoal,
        )
        Spacer(Modifier.height(14.dp))
        InfoCard(
            icon = "✎",
            message = "Tu pourras modifier ces informations dans les paramètres.",
        )
    }
}

@Composable
private fun SummaryCard(
    name: String,
    level: String,
    dailyGoal: Int,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = White,
        border = androidx.compose.foundation.BorderStroke(1.dp, Outline),
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(ForestSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "👤", fontSize = 19.sp)
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "RÉCAPITULATIF",
                        style = MaterialTheme.typography.labelMedium,
                        color = Muted,
                        letterSpacing = 1.sp,
                    )
                    Text(
                        text = "Profil de l’élève",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                    )
                }
                Text(text = "✿", color = Success, fontSize = 20.sp)
            }
            Spacer(Modifier.height(13.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Outline))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryField("Élève", name.ifBlank { "—" }, Modifier.weight(1f))
                SummaryField("Niveau", level, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryField("Professeur", TEACHER_NAME, Modifier.weight(1f))
                SummaryField("Voix", TEACHER_VOICE, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ForestSoft)
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "◷", color = Forest, fontSize = 14.sp)
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "Objectif quotidien",
                    style = MaterialTheme.typography.bodySmall,
                    color = Forest,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$dailyGoal min",
                    style = MaterialTheme.typography.labelLarge,
                    color = Forest,
                )
            }
        }
    }
}

@Composable
private fun SummaryField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun StepPage(
    step: Int,
    title: String,
    onBack: () -> Unit,
    primaryLabel: String,
    onPrimary: () -> Unit,
    primaryEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
    ) {
        StepHeader(step = step, title = title, onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Spacer(Modifier.height(8.dp))
            content()
            Spacer(Modifier.height(24.dp))
        }
        PrimaryButton(
            label = primaryLabel,
            onClick = onPrimary,
            enabled = primaryEnabled,
        )
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun StepHeader(
    step: Int,
    title: String,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(White)
                .border(1.dp, Outline, RoundedCornerShape(12.dp))
                .clickable(onClick = onBack)
                .semantics { contentDescription = "Retour" },
            contentAlignment = Alignment.Center,
        ) {
            Text(text = "‹", color = Ink, fontSize = 30.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = "Étape $step sur 4 · $title",
                style = MaterialTheme.typography.labelMedium,
                color = Muted,
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Outline),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(step / 4f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Forest),
                )
            }
        }
        Spacer(Modifier.width(44.dp))
    }
}

@Composable
private fun PrimaryButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Forest,
            contentColor = White,
            disabledContainerColor = Outline,
            disabledContentColor = Muted,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun InfoCard(
    icon: String,
    message: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(White)
            .border(1.dp, Outline, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = icon, color = Forest, fontSize = 18.sp)
        Spacer(Modifier.width(11.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = Muted,
        )
    }
}

@Composable
private fun SelectionMark(
    selected: Boolean,
    enabled: Boolean,
) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (selected) Forest else Color.Transparent)
            .border(
                1.dp,
                if (selected) Forest else Outline,
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Text(text = "✓", color = White, fontSize = 12.sp)
        } else if (!enabled) {
            Text(text = "—", color = Muted, fontSize = 10.sp)
        }
    }
}
