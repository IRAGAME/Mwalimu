package bi.mwalimu.orchestrator.core.session

import bi.mwalimu.orchestrator.core.CoreTestData
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.LearningError
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionLearningStateUpdaterTest {

    private val updater = SessionLearningStateUpdater(
        OrchestratorConfig(maxSessionLearningErrors = 2, maxSessionStrategies = 2),
    )

    @Test
    fun `incorrect answer stores evaluation attempt and error`() {
        val evaluation = evaluation(correct = false, attempt = 2, tag = "incorrect_option")
        val decision = CoreTestData.decision(
            strategy = PedagogicalStrategy.HINT,
            reasonCode = "answer_incorrect_hint",
        )

        val updated = updater.apply(
            current = LearningState(attempts = 1, strategiesUsed = listOf(PedagogicalStrategy.EXPLAIN)),
            evaluation = evaluation,
            decision = decision,
        )

        assertEquals(2, updated.attempts)
        assertEquals(evaluation, updated.lastAnswer)
        assertEquals(NeutralFixtures.competencyId, updated.targetCompetencyId)
        assertEquals(PedagogicalStrategy.HINT, updated.nextAction)
        assertEquals(
            listOf(PedagogicalStrategy.EXPLAIN, PedagogicalStrategy.HINT),
            updated.strategiesUsed,
        )
        assertEquals("incorrect_option", updated.recentErrors.single().code)
        assertEquals("answer_incorrect_hint", updated.recentErrors.single().description)
    }

    @Test
    fun `correct answer does not create a new error`() {
        val existing = LearningError("old_error", "ancienne erreur", NeutralFixtures.now)
        val evaluation = evaluation(correct = true, attempt = 3, tag = null)
        val decision = CoreTestData.decision(
            strategy = PedagogicalStrategy.REINFORCE,
            reasonCode = "answer_correct",
        )

        val updated = updater.apply(
            current = LearningState(
                attempts = 2,
                recentErrors = listOf(existing),
                strategiesUsed = listOf(PedagogicalStrategy.HINT),
            ),
            evaluation = evaluation,
            decision = decision,
        )

        assertEquals(3, updated.attempts)
        assertEquals(listOf(existing), updated.recentErrors)
        assertEquals(PedagogicalStrategy.REINFORCE, updated.nextAction)
        assertEquals(
            listOf(PedagogicalStrategy.HINT, PedagogicalStrategy.REINFORCE),
            updated.strategiesUsed,
        )
    }

    @Test
    fun `manual review is never stored as a failed attempt`() {
        val evaluation = evaluation(
            correct = false,
            attempt = 1,
            tag = "manual_review_required",
        )
        val decision = CoreTestData.decision(
            strategy = PedagogicalStrategy.ASK,
            reasonCode = "answer_manual_review",
        )

        val updated = updater.apply(
            current = LearningState(attempts = 2),
            evaluation = evaluation,
            decision = decision,
        )

        assertEquals(2, updated.attempts)
        assertEquals(evaluation, updated.lastAnswer)
        assertEquals(emptyList<LearningError>(), updated.recentErrors)
        assertEquals(PedagogicalStrategy.ASK, updated.nextAction)
    }

    @Test
    fun `recent errors and strategies stay bounded`() {
        val current = LearningState(
            recentErrors = (1..2).map { index ->
                LearningError("error-$index", "erreur $index", NeutralFixtures.now)
            },
            strategiesUsed = listOf(
                PedagogicalStrategy.EXPLAIN,
                PedagogicalStrategy.DEMONSTRATE,
            ),
        )

        val updated = updater.apply(
            current = current,
            evaluation = evaluation(correct = false, attempt = 4, tag = "new_error"),
            decision = CoreTestData.decision(
                strategy = PedagogicalStrategy.REMEDIATE,
                reasonCode = "answer_incorrect_remediation",
            ),
        )

        assertEquals(2, updated.recentErrors.size)
        assertEquals("new_error", updated.recentErrors.last().code)
        assertEquals(
            listOf(PedagogicalStrategy.DEMONSTRATE, PedagogicalStrategy.REMEDIATE),
            updated.strategiesUsed,
        )
        assertEquals(4, updated.attempts)
    }

    private fun evaluation(
        correct: Boolean,
        attempt: Int,
        tag: String?,
    ): AnswerEvaluation = AnswerEvaluation(
        correct = correct,
        score = if (correct) 1.0 else 0.0,
        normalizedAnswer = "answer",
        errorTags = listOfNotNull(tag),
        attemptNumber = attempt,
        evaluatedAt = NeutralFixtures.now,
    )
}
