package bi.mwalimu.orchestrator.model

import java.time.Instant

data class ExerciseOption(
    val optionId: String,
    val text: String,
)

data class Hint(
    val hintId: String,
    val level: Int,
    val text: String,
)

sealed interface AnswerSpec {
    data class Exact(
        val acceptedAnswers: Set<String>,
        val ignoreCase: Boolean = true,
        val ignoreAccents: Boolean = true,
    ) : AnswerSpec

    data class Numeric(
        val value: Double,
        val tolerance: Double = 0.0,
        val unit: String? = null,
    ) : AnswerSpec

    data class MultipleChoice(
        val correctOptionIds: Set<String>,
    ) : AnswerSpec

    data class Rubric(
        val criteria: List<String>,
    ) : AnswerSpec
}

data class Exercise(
    val exerciseId: ExerciseId,
    val lessonId: LessonId,
    val activityId: ActivityId? = null,
    val competencyId: CompetencyId,
    val prompt: String,
    val type: ExerciseType,
    val options: List<ExerciseOption> = emptyList(),
    val answerSpec: AnswerSpec,
    val hints: List<Hint> = emptyList(),
    val explanation: String = "",
    val difficulty: DifficultyLevel = DifficultyLevel.STANDARD,
    val language: LanguageCode,
    val validationStatus: ValidationStatus,
    val provenance: Provenance,
)

data class AnswerEvaluation(
    val correct: Boolean,
    val score: Double,
    val normalizedAnswer: String = "",
    val matchedAnswer: String? = null,
    val errorTags: List<String> = emptyList(),
    val attemptNumber: Int = 1,
    val evaluatedAt: Instant,
)

data class ExerciseAttempt(
    val exerciseId: ExerciseId,
    val answer: String,
    val evaluation: AnswerEvaluation,
    val attemptedAt: Instant,
)
