package bi.mwalimu.orchestrator.core.pedagogy

import bi.mwalimu.orchestrator.core.CoreTestData
import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.BoardActionType
import bi.mwalimu.orchestrator.model.CompetencyMastery
import bi.mwalimu.orchestrator.model.DifficultyLevel
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PedagogicalControllerTest {

    private val controller = DeterministicPedagogicalController()

    @Test
    fun `chooses explanation constraints for a question`() {
        val context = context(IntentType.ASK_QUESTION)

        val decision = controller.decide(PedagogicalRequest(context)).valueOrFail()

        assertEquals(PedagogicalStrategy.EXPLAIN, decision.strategy)
        assertEquals("concept_explanation", decision.reasonCode)
        assertEquals(NeutralFixtures.competencyId, decision.targetCompetencyId)
        assertEquals(ExpectedInput.TEXT, decision.nextExpectedInput)
        assertEquals(3, decision.constraints.maxSentences)
        assertEquals(60, decision.constraints.maxWords)
        assertTrue(decision.constraints.requireCitation)
        assertTrue(decision.constraints.includeExample)
        assertTrue(decision.constraints.allowedBoardActions.contains(BoardActionType.SHOW_STEP))
    }

    @Test
    fun `simplifies with supported difficulty and simple vocabulary`() {
        val context = context(IntentType.SIMPLIFY_EXPLANATION)

        val decision = controller.decide(PedagogicalRequest(context)).valueOrFail()

        assertEquals(PedagogicalStrategy.SIMPLIFY, decision.strategy)
        assertEquals(DifficultyLevel.SUPPORTED, decision.difficulty)
        assertTrue(decision.constraints.simplifyVocabulary)
        assertTrue(decision.constraints.includeExample)
        assertFalse(decision.constraints.revealFullSolution)
    }

    @Test
    fun `explicit hint expects an answer when an exercise is active`() {
        val context = context(IntentType.REQUEST_HINT, exerciseId = NeutralFixtures.exerciseId)

        val decision = controller.decide(
            PedagogicalRequest(context, exercise = NeutralFixtures.exercise),
        ).valueOrFail()

        assertEquals(PedagogicalStrategy.HINT, decision.strategy)
        assertEquals(ExpectedInput.ANSWER, decision.nextExpectedInput)
        assertFalse(decision.constraints.revealFullSolution)
        assertTrue(decision.constraints.askFollowUp)
    }

    @Test
    fun `reinforces a correct answer without requiring a citation`() {
        val context = context(IntentType.SUBMIT_ANSWER, exerciseId = NeutralFixtures.exerciseId)

        val decision = controller.decide(
            PedagogicalRequest(
                context = context,
                exercise = NeutralFixtures.exercise,
                answerEvaluation = evaluation(correct = true, attempt = 1),
            ),
        ).valueOrFail()

        assertEquals(PedagogicalStrategy.REINFORCE, decision.strategy)
        assertEquals("answer_correct", decision.reasonCode)
        assertEquals(ExpectedInput.NONE, decision.nextExpectedInput)
        assertFalse(decision.constraints.requireCitation)
    }

    @Test
    fun `gives a hint before revealing the correction`() {
        val context = context(IntentType.SUBMIT_ANSWER, exerciseId = NeutralFixtures.exerciseId)

        val decision = controller.decide(
            PedagogicalRequest(
                context = context,
                exercise = NeutralFixtures.exercise,
                answerEvaluation = evaluation(correct = false, attempt = 1),
            ),
        ).valueOrFail()

        assertEquals(PedagogicalStrategy.HINT, decision.strategy)
        assertEquals("answer_incorrect_hint", decision.reasonCode)
        assertEquals(ExpectedInput.ANSWER, decision.nextExpectedInput)
        assertFalse(decision.constraints.revealFullSolution)
    }

    @Test
    fun `remediates after a second incorrect answer`() {
        val context = context(IntentType.SUBMIT_ANSWER, exerciseId = NeutralFixtures.exerciseId)

        val decision = controller.decide(
            PedagogicalRequest(
                context = context,
                exercise = NeutralFixtures.exercise,
                answerEvaluation = evaluation(correct = false, attempt = 2),
            ),
        ).valueOrFail()

        assertEquals(PedagogicalStrategy.REMEDIATE, decision.strategy)
        assertEquals("answer_incorrect_remediation", decision.reasonCode)
        assertEquals(ExpectedInput.ANSWER, decision.nextExpectedInput)
        assertTrue(decision.constraints.includeExample)
        assertFalse(decision.constraints.revealFullSolution)
    }

    @Test
    fun `reveals the correction after the maximum attempts`() {
        val context = context(IntentType.SUBMIT_ANSWER, exerciseId = NeutralFixtures.exerciseId)

        val decision = controller.decide(
            PedagogicalRequest(
                context = context,
                exercise = NeutralFixtures.exercise,
                answerEvaluation = evaluation(correct = false, attempt = 3),
            ),
        ).valueOrFail()

        assertEquals(PedagogicalStrategy.CORRECT, decision.strategy)
        assertEquals("answer_incorrect_correction", decision.reasonCode)
        assertEquals(ExpectedInput.CONFIRMATION, decision.nextExpectedInput)
        assertTrue(decision.constraints.revealFullSolution)
        assertTrue(decision.constraints.allowedBoardActions.contains(BoardActionType.REVEAL_ANSWER))
    }

    @Test
    fun `does not treat an open response as incorrect`() {
        val context = context(IntentType.SUBMIT_ANSWER, exerciseId = NeutralFixtures.exerciseId)
        val evaluation = evaluation(correct = false, attempt = 1).copy(
            errorTags = listOf(ExerciseEvaluationTags.MANUAL_REVIEW_REQUIRED),
        )

        val decision = controller.decide(
            PedagogicalRequest(
                context = context,
                exercise = NeutralFixtures.exercise,
                answerEvaluation = evaluation,
            ),
        ).valueOrFail()

        assertEquals(PedagogicalStrategy.ASK, decision.strategy)
        assertEquals("answer_manual_review", decision.reasonCode)
        assertFalse(decision.constraints.revealFullSolution)
        assertFalse(decision.constraints.requireCitation)
    }

    @Test
    fun `refuses an exercise answer without deterministic evaluation`() {
        val context = context(IntentType.SUBMIT_ANSWER, exerciseId = NeutralFixtures.exerciseId)

        val error = controller.decide(
            PedagogicalRequest(context = context, exercise = NeutralFixtures.exercise),
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
    }

    @Test
    fun `asks for clarification on unknown intent`() {
        val context = context(IntentType.UNKNOWN)

        val decision = controller.decide(PedagogicalRequest(context)).valueOrFail()

        assertEquals(PedagogicalStrategy.ASK, decision.strategy)
        assertEquals("intent_unknown", decision.reasonCode)
        assertEquals(DifficultyLevel.SUPPORTED, decision.difficulty)
        assertFalse(decision.constraints.requireCitation)
    }

    @Test
    fun `lowers difficulty when the competency is a known difficulty`() {
        val profile = NeutralFixtures.learnerProfile.copy(
            difficulties = listOf(NeutralFixtures.competencyId),
        )
        val context = CoreTestData.turnContext(
            intent = CoreTestData.intentResult(IntentType.ASK_QUESTION),
            profile = profile,
        )

        val decision = controller.decide(PedagogicalRequest(context)).valueOrFail()

        assertEquals(DifficultyLevel.SUPPORTED, decision.difficulty)
    }

    @Test
    fun `raises difficulty when mastery is high`() {
        val profile = NeutralFixtures.learnerProfile.copy(
            mastery = listOf(
                CompetencyMastery(
                    competencyId = NeutralFixtures.competencyId,
                    score = 0.9,
                ),
            ),
        )
        val context = CoreTestData.turnContext(
            intent = CoreTestData.intentResult(IntentType.ASK_QUESTION),
            profile = profile,
        )

        val decision = controller.decide(PedagogicalRequest(context)).valueOrFail()

        assertEquals(DifficultyLevel.CHALLENGE, decision.difficulty)
    }

    private fun context(
        intent: IntentType,
        exerciseId: bi.mwalimu.orchestrator.model.ExerciseId? = null,
    ) = CoreTestData.turnContext(
        intent = CoreTestData.intentResult(intent),
        session = NeutralFixtures.session.copy(currentExerciseId = exerciseId),
    )

    private fun evaluation(
        correct: Boolean,
        attempt: Int,
    ): AnswerEvaluation = AnswerEvaluation(
        correct = correct,
        score = if (correct) 1.0 else 0.0,
        normalizedAnswer = if (correct) "b" else "a",
        matchedAnswer = if (correct) "b" else null,
        attemptNumber = attempt,
        evaluatedAt = NeutralFixtures.now,
    )
}
