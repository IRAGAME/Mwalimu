package bi.mwalimu.app.content

import androidx.compose.ui.graphics.Color
import bi.mwalimu.app.ui.theme.Clay
import bi.mwalimu.app.ui.theme.ClaySoft
import bi.mwalimu.app.ui.theme.Sky
import bi.mwalimu.app.ui.theme.SkySoft
import bi.mwalimu.app.ui.theme.Violet
import bi.mwalimu.app.ui.theme.VioletSoft
import bi.mwalimu.education.core.api.EducationCore
import bi.mwalimu.education.core.api.LessonResult
import bi.mwalimu.education.core.model.Availability
import bi.mwalimu.education.core.model.BoardActionType
import bi.mwalimu.education.core.model.LifecycleStatus
import bi.mwalimu.education.core.model.SourceType
import bi.mwalimu.education.core.model.Lesson as EducationLesson
import bi.mwalimu.education.core.model.ModuleId
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Lit les chapitres affichés par l'application directement depuis le vrai
 * Education Core.
 *
 * Le mapping reste volontairement limité à la forme d'affichage existante
 * (`DemoChapter`) pour ne pas modifier les écrans pendant la migration. Les
 * conventions d'identifiants internes des modules sont explicites :
 * - activités `*-SEC-*` → sections de cours ;
 * - blocs `*-KEY-*` → points à retenir ;
 * - blocs `*-EX-*` → exemple résolu.
 *
 * En cas de contenu absent ou invalide, la source de démonstration peut servir
 * de repli local. Aucun chapitre n'est inventé.
 */
class EducationCoreContentSource(
    private val core: EducationCore,
    /**
     * Modules à afficher, dans l'ordre voulu. Quand la liste est absente, tous
     * les modules du catalogue embarqué sont chargés dans l'ordre de
     * `library.json`. Cela permet d'ajouter une matière sans modifier l'écran.
     */
    private val moduleIds: List<ModuleId>? = null,
    private val fallback: LearningContentSource? = null,
) : LearningContentSource {

    override fun chapters(): List<DemoChapter> {
        val mapped = runCatching { mapChapters() }.getOrDefault(emptyList())
        if (mapped.isNotEmpty()) return mapped
        return fallback?.chapters().orEmpty()
    }

    private fun mapChapters(): List<DemoChapter> {
        val ids = moduleIds ?: core.library().modules.map { entry -> entry.moduleId }
        return ids.flatMap { id ->
            val module = core.module(id) ?: return@flatMap emptyList()
            module.lessons
                .filter { ref -> ref.availability == Availability.AVAILABLE }
                .sortedBy { ref -> ref.order }
                .mapNotNull { ref ->
                    val lesson = when (val result = core.lesson(ref.lessonId)) {
                        is LessonResult.Available -> result.lesson
                        else -> null
                    } ?: return@mapNotNull null
                    lesson.toChapter(
                        level = module.gradeLabel,
                        subjectLabel = module.subjectLabel,
                    )
                }
        }
    }
}

private data class ChapterVisual(
    val shortTitle: String,
    val emoji: String,
    val accent: Color,
    val accentSoft: Color,
)

private val CHAPTER_VISUALS = mapOf(
    "ENT-G7-024" to ChapterVisual("Qualités", "🌱", Clay, ClaySoft),
    "FRA-G7-047" to ChapterVisual("L'emploi de leur et leurs", "✍️", Violet, VioletSoft),
)

private val DEFAULT_VISUAL = ChapterVisual(
    shortTitle = "Leçon",
    emoji = "📘",
    accent = Sky,
    accentSoft = SkySoft,
)

private fun EducationLesson.toChapter(level: String, subjectLabel: String): DemoChapter {
    val visual = CHAPTER_VISUALS[lessonId.value] ?: DEFAULT_VISUAL
    val keyPoints = content
        .filter { block -> block.blockId.value.contains("-KEY-") }
        .sortedBy { block -> block.blockId.value.numericSuffix() }
        .mapNotNull { block -> block.text?.takeIf { value -> value.isNotBlank() } }
        .ifEmpty {
            objectives.mapNotNull { objective ->
                objective.text.takeIf { value -> value.isNotBlank() }
            }
        }

    val sections = activities
        .filter { activity -> activity.activityId.value.contains("-SEC-") }
        .sortedBy { activity -> activity.activityId.value.numericSuffix() }
        .map { activity ->
            DemoSection(
                heading = activity.title,
                body = activity.instructions,
                boardItems = activity.boardActions.mapNotNull { action ->
                    if (action.action != BoardActionType.SHOW_TEXT) return@mapNotNull null
                    val text = action.payload["text"]?.jsonPrimitive?.contentOrNull
                        ?: return@mapNotNull null
                    val style = action.payload["style"]?.jsonPrimitive?.contentOrNull ?: "BODY"
                    DemoBoardItem(text = text, style = style)
                },
            )
        }
        .ifEmpty {
            content
                .filter { block -> block.blockId.value.contains("-SEC-") }
                .sortedBy { block -> block.blockId.value.numericSuffix() }
                .mapNotNull { block ->
                    val text = block.text?.takeIf { value -> value.isNotBlank() } ?: return@mapNotNull null
                    val separator = " — "
                    val index = text.indexOf(separator)
                    if (index > 0) {
                        DemoSection(
                            heading = text.substring(0, index),
                            body = text.substring(index + separator.length),
                        )
                    } else {
                        DemoSection("Cours", text)
                    }
                }
        }

    val statement = content
        .firstOrNull { block -> block.blockId.value.contains("-EX-STATEMENT") }
        ?.text
        .orEmpty()
    val steps = content
        .filter { block -> block.blockId.value.contains("-EX-STEP-") }
        .sortedBy { block -> block.blockId.value.numericSuffix() }
        .mapNotNull { block -> block.text?.takeIf { value -> value.isNotBlank() } }
    val answer = content
        .firstOrNull { block -> block.blockId.value.contains("-EX-ANSWER") }
        ?.text
        .orEmpty()

    val questions = exercises.mapNotNull { exercise ->
        val correctIds = exercise.correctChoiceIds.map { choiceId -> choiceId.value }.toSet()
        val correctIndex = exercise.choices.indexOfFirst { choice -> choice.choiceId.value in correctIds }
        if (correctIndex < 0 || exercise.choices.isEmpty()) return@mapNotNull null
        DemoQuestion(
            prompt = exercise.prompt,
            options = exercise.choices.map { choice -> choice.label },
            correctIndex = correctIndex,
            explanation = exercise.feedback?.explanation
                ?: exercise.feedback?.correct
                ?: exercise.feedback?.incorrect
                ?: exercise.validationNote
                ?: "Relis la leçon puis réessaie.",
            difficulty = exercise.difficulty.coerceIn(1, 3),
            exerciseId = exercise.exerciseId.value,
            choiceIds = exercise.choices.map { choice -> choice.choiceId.value },
        )
    }

    return DemoChapter(
        id = lessonId.value,
        title = title,
        shortTitle = visual.shortTitle,
        summary = description,
        emoji = visual.emoji,
        accent = visual.accent,
        accentSoft = visual.accentSoft,
        // La progression réelle est enregistrée dans SQLite et affichée par
        // l'écran Progrès ; on n'invente pas de pourcentage ici.
        progress = 0f,
        duration = "$estimatedDurationMinutes min",
        level = level,
        sections = sections,
        keyPoints = keyPoints,
        example = DemoExample(
            statement = statement,
            steps = steps,
            answer = answer,
        ),
        questions = questions,
        subjectLabel = subjectLabel,
        contentNotice = contentNotice(),
    )
}

private fun EducationLesson.contentNotice(): String? = when {
    status == LifecycleStatus.VALIDATED && sourceType == SourceType.OFFICIAL -> null
    sourceType == SourceType.RECONSTRUCTED ->
        "Contenu reconstruit, non validé par un enseignant."
    status == LifecycleStatus.DRAFT ->
        "Contenu en brouillon, non validé par un enseignant."
    status == LifecycleStatus.REVIEW -> "Contenu en cours de révision."
    status == LifecycleStatus.ARCHIVED -> "Contenu archivé, non vérifié."
    else -> "Contenu non vérifié."
}

private fun String.numericSuffix(): Int =
    substringAfterLast('-').toIntOrNull() ?: Int.MAX_VALUE
