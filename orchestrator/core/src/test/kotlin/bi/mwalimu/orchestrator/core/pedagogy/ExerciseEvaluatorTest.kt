package bi.mwalimu.orchestrator.core.pedagogy

import bi.mwalimu.orchestrator.model.AnswerSpec
import bi.mwalimu.orchestrator.model.Exercise
import bi.mwalimu.orchestrator.model.ExerciseOption
import bi.mwalimu.orchestrator.model.ExerciseType
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseEvaluatorTest {

    private val evaluator = DeterministicExerciseEvaluator()

    @Test
    fun `evaluates an exact answer ignoring case and accents`() {
        val exercise = exercise(
            answerSpec = AnswerSpec.Exact(setOf("Élève")),
            type = ExerciseType.SHORT_ANSWER,
        )

        val evaluation = evaluator.evaluate(exercise, "eleve", evaluatedAt = NeutralFixtures.now)

        assertTrue(evaluation.correct)
        assertEquals(1.0, evaluation.score, 0.0)
        assertEquals("Élève", evaluation.matchedAnswer)
    }

    @Test
    fun `rejects a wrong exact answer`() {
        val exercise = exercise(
            answerSpec = AnswerSpec.Exact(setOf("Paris")),
            type = ExerciseType.SHORT_ANSWER,
        )

        val evaluation = evaluator.evaluate(exercise, "Lyon", evaluatedAt = NeutralFixtures.now)

        assertFalse(evaluation.correct)
        assertEquals(0.0, evaluation.score, 0.0)
        assertTrue(evaluation.errorTags.contains("incorrect"))
    }

    @Test
    fun `evaluates numeric answers with tolerance and comma`() {
        val exercise = exercise(
            answerSpec = AnswerSpec.Numeric(value = 12.5, tolerance = 0.1),
            type = ExerciseType.NUMERIC,
        )

        val correct = evaluator.evaluate(exercise, "12,55 cm", evaluatedAt = NeutralFixtures.now)
        val wrong = evaluator.evaluate(exercise, "12,7", evaluatedAt = NeutralFixtures.now)
        val invalid = evaluator.evaluate(exercise, "beaucoup", evaluatedAt = NeutralFixtures.now)

        assertTrue(correct.correct)
        assertEquals("12.5", correct.matchedAnswer)
        assertFalse(wrong.correct)
        assertFalse(invalid.correct)
        assertTrue(invalid.errorTags.contains("invalid_number"))
    }

    @Test
    fun `evaluates a multiple choice answer by option id or text`() {
        val exercise = NeutralFixtures.exercise

        val byId = evaluator.evaluate(exercise, "b", evaluatedAt = NeutralFixtures.now)
        val byText = evaluator.evaluate(exercise, "Deuxième réponse", evaluatedAt = NeutralFixtures.now)

        assertTrue(byId.correct)
        assertTrue(byText.correct)
        assertEquals("b", byText.matchedAnswer)
    }

    @Test
    fun `evaluates a multiple selection`() {
        val exercise = exercise(
            answerSpec = AnswerSpec.MultipleChoice(setOf("a", "c")),
            options = listOf(
                ExerciseOption("a", "Alpha"),
                ExerciseOption("b", "Beta"),
                ExerciseOption("c", "Gamma"),
            ),
        )

        val evaluation = evaluator.evaluate(exercise, "a; c", evaluatedAt = NeutralFixtures.now)

        assertTrue(evaluation.correct)
        assertEquals("a,c", evaluation.normalizedAnswer)
    }

    @Test
    fun `reports unknown and incomplete choices`() {
        val singleChoice = NeutralFixtures.exercise
        val multiChoice = exercise(
            answerSpec = AnswerSpec.MultipleChoice(setOf("a", "b")),
            options = listOf(
                ExerciseOption("a", "Alpha"),
                ExerciseOption("b", "Beta"),
            ),
        )

        val unknown = evaluator.evaluate(singleChoice, "z", evaluatedAt = NeutralFixtures.now)
        val correctPlusUnknown = evaluator.evaluate(
            singleChoice,
            "b; z",
            evaluatedAt = NeutralFixtures.now,
        )
        val missing = evaluator.evaluate(multiChoice, "a", evaluatedAt = NeutralFixtures.now)

        assertFalse(unknown.correct)
        assertTrue(unknown.errorTags.contains("unknown_option"))
        assertFalse(correctPlusUnknown.correct)
        assertTrue(correctPlusUnknown.errorTags.contains("unknown_option"))
        assertFalse(missing.correct)
        assertTrue(missing.errorTags.contains("missing_choice"))
    }

    @Test
    fun `evaluates a single choice by option id or label`() {
        val options = NeutralFixtures.exercise.options

        val byId = evaluator.evaluateChoice(
            answer = "b",
            options = options,
            correctOptionIds = setOf("b"),
            evaluatedAt = NeutralFixtures.now,
        )
        val byLabel = evaluator.evaluateChoice(
            answer = "Deuxième réponse",
            options = options,
            correctOptionIds = setOf("b"),
            evaluatedAt = NeutralFixtures.now,
        )
        val wrong = evaluator.evaluateChoice(
            answer = "a",
            options = options,
            correctOptionIds = setOf("b"),
            evaluatedAt = NeutralFixtures.now,
        )

        assertTrue(byId.correct)
        assertTrue(byLabel.correct)
        assertFalse(wrong.correct)
        assertTrue(wrong.errorTags.contains("wrong_choice"))
    }

    @Test
    fun `never grades an open response`() {
        val exercise = exercise(
            answerSpec = AnswerSpec.Rubric(listOf("Argument clair", "Exemple pertinent")),
            type = ExerciseType.OPEN_RESPONSE,
        )

        val evaluation = evaluator.evaluate(
            exercise,
            "Une réponse développée.",
            evaluatedAt = NeutralFixtures.now,
        )

        assertFalse(evaluation.correct)
        assertEquals(0.0, evaluation.score, 0.0)
        assertTrue(evaluation.errorTags.contains("manual_review_required"))
        assertNull(evaluation.matchedAnswer)
    }

    @Test
    fun `rejects an empty answer without throwing`() {
        val evaluation = evaluator.evaluate(
            NeutralFixtures.exercise,
            "   ",
            evaluatedAt = NeutralFixtures.now,
        )

        assertFalse(evaluation.correct)
        assertTrue(evaluation.errorTags.contains("empty_answer"))
    }

    private fun exercise(
        answerSpec: AnswerSpec,
        type: ExerciseType = ExerciseType.MULTIPLE_CHOICE,
        options: List<ExerciseOption> = emptyList(),
    ): Exercise = NeutralFixtures.exercise.copy(
        type = type,
        answerSpec = answerSpec,
        options = options,
    )
}
