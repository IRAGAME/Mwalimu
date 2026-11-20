package bi.mwalimu.orchestrator.core.session

import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardActionId
import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.ConversationSummary
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.LearningError
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.TurnId
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionSnapshotCompactorTest {

    private val compactor = SessionSnapshotCompactor(
        OrchestratorConfig(
            maxSessionTurns = 2,
            maxSessionBoardActions = 1,
            maxSessionLearningErrors = 1,
            maxSessionStrategies = 1,
            maxSessionMasteryEntries = 1,
            maxSessionTurnCharacters = 4,
            maxSessionSummaryCharacters = 5,
            maxSessionSnapshotBytes = 100,
        ),
    )

    @Test
    fun `compact trims every bounded list and text field`() {
        val snapshot = NeutralFixtures.session.copy(
            recentTurns = (1..4).map { index ->
                ConversationTurn(
                    turnId = TurnId("turn-$index"),
                    role = ConversationRole.STUDENT,
                    text = "message-$index",
                    occurredAt = NeutralFixtures.now,
                )
            },
            lastBoardActions = (1..3).map { index ->
                BoardAction.ShowText(
                    actionId = BoardActionId("action-$index"),
                    order = index,
                    source = BoardActionSource.MODEL,
                    text = "action-$index",
                )
            },
            conversationSummary = ConversationSummary(
                text = "resume-long",
                summarizedTurnCount = 4,
                updatedAt = NeutralFixtures.now,
            ),
            learningState = NeutralFixtures.session.learningState.copy(
                recentErrors = (1..3).map { index ->
                    LearningError("error-$index", "description-$index", NeutralFixtures.now)
                },
            ),
        )

        val compacted = compactor.compact(snapshot).valueOrFail()

        assertEquals(listOf("turn-3", "turn-4"), compacted.recentTurns.map { turn -> turn.turnId?.value })
        assertEquals(listOf("mess", "mess"), compacted.recentTurns.map { turn -> turn.text })
        assertEquals(listOf("action-3"), compacted.lastBoardActions.map { action -> action.actionId.value })
        assertEquals("resum", compacted.conversationSummary?.text)
        assertEquals(1, compacted.learningState.recentErrors.size)
    }

    @Test
    fun `compactToFit removes optional data until the budget is met`() {
        val snapshot = NeutralFixtures.session.copy(
            recentTurns = (1..10).map { index ->
                ConversationTurn(
                    turnId = TurnId("turn-$index"),
                    role = ConversationRole.TUTOR,
                    text = "message-$index",
                    occurredAt = NeutralFixtures.now,
                )
            },
            lastBoardActions = (1..3).map { index ->
                BoardAction.ShowText(
                    actionId = BoardActionId("action-$index"),
                    order = index,
                    source = BoardActionSource.MODEL,
                    text = "action",
                )
            },
            conversationSummary = ConversationSummary(
                text = "resume",
                summarizedTurnCount = 2,
                updatedAt = NeutralFixtures.now,
            ),
        )
        val sizer = SessionSnapshotSizer { candidate ->
            100 +
                candidate.recentTurns.size * 10 +
                candidate.lastBoardActions.size * 10 +
                (candidate.conversationSummary?.text?.length ?: 0)
        }

        val compacted = compactor.compactToFit(snapshot, sizer).valueOrFail()

        assertTrue(compacted.lastBoardActions.isEmpty())
        assertTrue(compacted.recentTurns.size < snapshot.recentTurns.size)
        assertNull(compacted.conversationSummary)
        assertTrue(sizer.sizeBytes(compacted) <= 100)
    }

    @Test
    fun `compactToFit fails when critical data alone exceeds the budget`() {
        val error = compactor
            .compactToFit(NeutralFixtures.session, SessionSnapshotSizer { 501 })
            .failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
    }

    @Test
    fun `compact rejects an unsupported schema`() {
        val error = compactor
            .compact(NeutralFixtures.session.copy(schemaVersion = 99))
            .failureOrFail()

        assertEquals(OrchestratorErrorCode.PERSISTENCE_FAILED, error.code)
    }
}
