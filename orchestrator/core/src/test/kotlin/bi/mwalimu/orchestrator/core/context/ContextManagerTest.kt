package bi.mwalimu.orchestrator.core.context

import bi.mwalimu.orchestrator.core.CoreTestData
import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContextManagerTest {

    @Test
    fun `keeps only the configured number of recent turns`() = runTest {
        val manager = BudgetedContextManager(OrchestratorConfig(maxHistoryTurns = 3))
        val session = NeutralFixtures.session.copy(
            recentTurns = (0 until 8).map { index -> turn(index) },
        )

        val context = manager.build(
            input = CoreTestData.normalizedInput("Question courte"),
            intent = CoreTestData.intentResult(),
            profile = NeutralFixtures.learnerProfile,
            session = session,
            lesson = NeutralFixtures.lesson,
        ).valueOrFail()

        assertEquals(3, context.recentConversation.size)
        assertEquals("tour-7", context.recentConversation.last().text)
    }

    @Test
    fun `drops oldest history to fit the token budget`() = runTest {
        val manager = BudgetedContextManager(
            OrchestratorConfig(
                maxInputTokens = 100,
                maxHistoryTurns = 10,
                maxEvidenceCharacters = 100,
            ),
        )
        val session = NeutralFixtures.session.copy(
            recentTurns = (0 until 10).map { index ->
                turn(index, text = "Tour précédent numéro $index avec un texte assez long.")
            },
        )

        val context = manager.build(
            input = CoreTestData.normalizedInput("Question courte"),
            intent = CoreTestData.intentResult(),
            profile = NeutralFixtures.learnerProfile,
            session = session,
            lesson = NeutralFixtures.lesson,
        ).valueOrFail()

        assertTrue(context.recentConversation.size < 10)
        assertTrue(context.estimatedTokensUsed <= context.budget.maxInputTokens)
    }

    @Test
    fun `fails when mandatory context exceeds the budget`() = runTest {
        val manager = BudgetedContextManager(
            OrchestratorConfig(
                maxInputTokens = 20,
                maxEvidenceCharacters = 100,
            ),
        )

        val error = manager.build(
            input = CoreTestData.normalizedInput("Question courte"),
            intent = CoreTestData.intentResult(),
            profile = NeutralFixtures.learnerProfile,
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.CONTEXT_LIMIT_EXCEEDED, error.code)
    }

    @Test
    fun `rejects a profile that does not belong to the session`() = runTest {
        val manager = BudgetedContextManager()

        val error = manager.build(
            input = CoreTestData.normalizedInput("Question courte"),
            intent = CoreTestData.intentResult(),
            profile = NeutralFixtures.learnerProfile.copy(studentId = StudentId("other-student")),
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
    }

    @Test
    fun `rejects a closed session`() = runTest {
        val manager = BudgetedContextManager()

        val error = manager.build(
            input = CoreTestData.normalizedInput("Question courte"),
            intent = CoreTestData.intentResult(),
            profile = NeutralFixtures.learnerProfile,
            session = NeutralFixtures.session.copy(status = SessionStatus.CLOSED),
            lesson = NeutralFixtures.lesson,
        ).failureOrFail()

        assertEquals(OrchestratorErrorCode.INVALID_REQUEST, error.code)
    }

    private fun turn(
        index: Int,
        text: String = "tour-$index",
    ): ConversationTurn = ConversationTurn(
        role = if (index % 2 == 0) ConversationRole.STUDENT else ConversationRole.TUTOR,
        text = text,
        occurredAt = NeutralFixtures.now,
    )
}
