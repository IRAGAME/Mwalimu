package bi.mwalimu.orchestrator.core.pedagogy

import bi.mwalimu.orchestrator.core.common.TextNormalizer
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.AnswerSpec
import bi.mwalimu.orchestrator.model.Exercise
import bi.mwalimu.orchestrator.model.ExerciseOption
import java.text.Normalizer
import java.time.Instant
import java.util.Locale

interface ExerciseEvaluator {
    fun evaluate(
        exercise: Exercise,
        answer: String,
        attemptNumber: Int = 1,
        evaluatedAt: Instant,
    ): AnswerEvaluation
}

/**
 * Correction déterministe des exercices fermés.
 *
 * Les réponses ouvertes (`AnswerSpec.Rubric`) ne sont jamais notées par le
 * modèle : elles sont marquées pour revue humaine ou pour une politique
 * pédagogique ultérieure.
 */
class DeterministicExerciseEvaluator : ExerciseEvaluator {

    /**
     * Corrige une sélection fermée sans construire un exercice complet.
     *
     * Utilisé par les écrans de quiz qui ne possèdent qu'un identifiant de
     * choix et des libellés. La correction reste identique à celle de
     * [evaluate] pour les exercices à choix multiples.
     */
    fun evaluateChoice(
        answer: String,
        options: List<ExerciseOption>,
        correctOptionIds: Set<String>,
        attemptNumber: Int = 1,
        evaluatedAt: Instant = Instant.now(),
    ): AnswerEvaluation = evaluateMultipleChoice(
        spec = AnswerSpec.MultipleChoice(correctOptionIds),
        answer = TextNormalizer.normalize(answer),
        options = options,
        attemptNumber = attemptNumber,
        evaluatedAt = evaluatedAt,
    )

    override fun evaluate(
        exercise: Exercise,
        answer: String,
        attemptNumber: Int,
        evaluatedAt: Instant,
    ): AnswerEvaluation {
        val normalizedInput = TextNormalizer.normalize(answer)
        if (normalizedInput.isBlank()) {
            return evaluation(
                correct = false,
                score = 0.0,
                normalizedAnswer = "",
                matchedAnswer = null,
                errorTags = listOf(ExerciseEvaluationTags.EMPTY_ANSWER),
                attemptNumber = attemptNumber,
                evaluatedAt = evaluatedAt,
            )
        }

        return when (val spec = exercise.answerSpec) {
            is AnswerSpec.Exact -> evaluateExact(spec, normalizedInput, attemptNumber, evaluatedAt)
            is AnswerSpec.Numeric -> evaluateNumeric(spec, normalizedInput, attemptNumber, evaluatedAt)
            is AnswerSpec.MultipleChoice -> evaluateMultipleChoice(
                spec = spec,
                answer = normalizedInput,
                options = exercise.options,
                attemptNumber = attemptNumber,
                evaluatedAt = evaluatedAt,
            )
            is AnswerSpec.Rubric -> evaluation(
                correct = false,
                score = 0.0,
                normalizedAnswer = normalizedInput,
                matchedAnswer = null,
                errorTags = listOf(ExerciseEvaluationTags.MANUAL_REVIEW_REQUIRED),
                attemptNumber = attemptNumber,
                evaluatedAt = evaluatedAt,
            )
        }
    }

    private fun evaluateExact(
        spec: AnswerSpec.Exact,
        answer: String,
        attemptNumber: Int,
        evaluatedAt: Instant,
    ): AnswerEvaluation {
        val normalized = normalizeAnswer(answer, spec.ignoreCase, spec.ignoreAccents)
        val matched = spec.acceptedAnswers.firstOrNull { candidate ->
            normalizeAnswer(candidate, spec.ignoreCase, spec.ignoreAccents) == normalized
        }
        val correct = matched != null
        return evaluation(
            correct = correct,
            score = if (correct) 1.0 else 0.0,
            normalizedAnswer = normalized,
            matchedAnswer = matched,
            errorTags = if (correct) emptyList() else listOf(ExerciseEvaluationTags.INCORRECT),
            attemptNumber = attemptNumber,
            evaluatedAt = evaluatedAt,
        )
    }

    private fun evaluateNumeric(
        spec: AnswerSpec.Numeric,
        answer: String,
        attemptNumber: Int,
        evaluatedAt: Instant,
    ): AnswerEvaluation {
        val parsed = NUMBER.find(answer)?.value?.replace(',', '.')?.toDoubleOrNull()
        if (parsed == null) {
            return evaluation(
                correct = false,
                score = 0.0,
                normalizedAnswer = answer,
                matchedAnswer = null,
                errorTags = listOf(ExerciseEvaluationTags.INVALID_NUMBER),
                attemptNumber = attemptNumber,
                evaluatedAt = evaluatedAt,
            )
        }

        val tolerance = spec.tolerance.coerceAtLeast(0.0)
        val correct = kotlin.math.abs(parsed - spec.value) <= tolerance
        val canonicalAnswer = formatNumber(spec.value)
        return evaluation(
            correct = correct,
            score = if (correct) 1.0 else 0.0,
            normalizedAnswer = canonicalAnswer,
            matchedAnswer = if (correct) canonicalAnswer else null,
            errorTags = if (correct) emptyList() else listOf(ExerciseEvaluationTags.INCORRECT),
            attemptNumber = attemptNumber,
            evaluatedAt = evaluatedAt,
        )
    }

    private fun evaluateMultipleChoice(
        spec: AnswerSpec.MultipleChoice,
        answer: String,
        options: List<ExerciseOption>,
        attemptNumber: Int,
        evaluatedAt: Instant,
    ): AnswerEvaluation {
        val optionByToken = buildMap {
            options.forEach { option ->
                put(TextNormalizer.forMatching(option.optionId), option.optionId)
                put(TextNormalizer.forMatching(option.text), option.optionId)
            }
        }

        val tokens = answer
            .split(',', ';')
            .map { token -> TextNormalizer.forMatching(token) }
            .filter { token -> token.isNotBlank() }

        if (tokens.isEmpty()) {
            return evaluation(
                correct = false,
                score = 0.0,
                normalizedAnswer = "",
                matchedAnswer = null,
                errorTags = listOf(ExerciseEvaluationTags.EMPTY_ANSWER),
                attemptNumber = attemptNumber,
                evaluatedAt = evaluatedAt,
            )
        }

        val selected = linkedSetOf<String>()
        var unknownOption = false
        tokens.forEach { token ->
            val optionId = optionByToken[token] ?: spec.correctOptionIds
                .firstOrNull { id -> TextNormalizer.forMatching(id) == token }
            if (optionId == null) {
                unknownOption = true
            } else {
                selected += optionId
            }
        }

        val correct = !unknownOption && selected == spec.correctOptionIds
        val errorTags = when {
            unknownOption -> listOf(ExerciseEvaluationTags.UNKNOWN_OPTION)
            correct -> emptyList()
            selected.size < spec.correctOptionIds.size -> listOf(ExerciseEvaluationTags.MISSING_CHOICE)
            else -> listOf(ExerciseEvaluationTags.WRONG_CHOICE)
        }

        return evaluation(
            correct = correct,
            score = if (correct) 1.0 else 0.0,
            normalizedAnswer = selected.sorted().joinToString(","),
            matchedAnswer = if (correct) spec.correctOptionIds.sorted().joinToString(",") else null,
            errorTags = errorTags,
            attemptNumber = attemptNumber,
            evaluatedAt = evaluatedAt,
        )
    }

    private fun normalizeAnswer(
        raw: String,
        ignoreCase: Boolean,
        ignoreAccents: Boolean,
    ): String {
        var value = TextNormalizer.normalize(raw)
            .replace(WHITESPACE, " ")
            .trim()
            .removeSuffix(".")
            .trim()
        if (ignoreAccents) {
            value = Normalizer
                .normalize(value, Normalizer.Form.NFD)
                .replace(DIACRITICS, "")
        }
        if (ignoreCase) {
            value = value.lowercase(Locale.ROOT)
        }
        return value
    }

    private fun formatNumber(value: Double): String =
        if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()

    private fun evaluation(
        correct: Boolean,
        score: Double,
        normalizedAnswer: String,
        matchedAnswer: String?,
        errorTags: List<String>,
        attemptNumber: Int,
        evaluatedAt: Instant,
    ): AnswerEvaluation = AnswerEvaluation(
        correct = correct,
        score = score,
        normalizedAnswer = normalizedAnswer,
        matchedAnswer = matchedAnswer,
        errorTags = errorTags,
        attemptNumber = attemptNumber,
        evaluatedAt = evaluatedAt,
    )

    private companion object {
        val NUMBER = Regex("[-+]?\\d+(?:[.,]\\d+)?")
        val WHITESPACE = Regex("\\s+")
        val DIACRITICS = Regex("\\p{M}+")
    }
}
