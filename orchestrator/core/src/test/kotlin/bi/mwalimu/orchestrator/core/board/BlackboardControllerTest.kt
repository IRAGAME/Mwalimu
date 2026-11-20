package bi.mwalimu.orchestrator.core.board

import bi.mwalimu.orchestrator.core.CoreTestData
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.BoardActionType
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PedagogicalConstraints
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.ValidatedResponse
import bi.mwalimu.orchestrator.testing.FixedClock
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import bi.mwalimu.orchestrator.testing.SequentialIdGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackboardControllerTest {

    @Test
    fun `builds a clear ordered board with steps and a student wait`() {
        val controller = controller()
        val response = ValidatedResponse(
            draft = CoreTestData.draft(
                steps = listOf("Première étape", "Deuxième étape"),
                followUpQuestion = "As-tu compris ?",
            ),
            citations = NeutralFixtures.evidence.passages.map { passage ->
                bi.mwalimu.orchestrator.model.Citation(
                    resourceId = passage.resourceId,
                    passageId = passage.passageId,
                    title = passage.title,
                    locator = passage.locator,
                    validationStatus = passage.validationStatus,
                )
            },
        )

        val batch = controller.build(
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
            decision = CoreTestData.decision(
                strategy = PedagogicalStrategy.EXPLAIN,
                constraints = PedagogicalConstraints(
                    allowedBoardActions = setOf(
                        BoardActionType.SHOW_TEXT,
                        BoardActionType.SHOW_STEP,
                        BoardActionType.WAIT_FOR_STUDENT,
                    ),
                ),
                nextExpectedInput = ExpectedInput.TEXT,
            ),
            response = response,
        ).valueOrFail()

        assertEquals(NeutralFixtures.sessionId, batch.sessionId)
        assertEquals(5, batch.actions.size)
        assertEquals(
            listOf(
                BoardActionType.CLEAR_BOARD,
                BoardActionType.SHOW_TEXT,
                BoardActionType.SHOW_STEP,
                BoardActionType.SHOW_STEP,
                BoardActionType.WAIT_FOR_STUDENT,
            ),
            batch.actions.map { action -> action.type },
        )
        assertEquals(BoardActionSource.SYSTEM, batch.actions.first().source)
        assertEquals(BoardActionSource.LESSON_CONTENT, batch.actions[1].source)
        assertEquals(BoardActionSource.MODEL, batch.actions[2].source)
        assertTrue(batch.requiresStudentAction)
        assertEquals(listOf(1, 2, 3, 4, 5), batch.actions.map { action -> action.order })
    }

    @Test
    fun `reveals the answer for a correction without duplicating it`() {
        val controller = controller()
        val response = ValidatedResponse(
            draft = CoreTestData.draft(
                answer = "La bonne réponse est b.",
                steps = emptyList(),
                citations = emptyList(),
                followUpQuestion = null,
            ),
            citations = emptyList(),
        )

        val batch = controller.build(
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
            decision = CoreTestData.decision(
                strategy = PedagogicalStrategy.CORRECT,
                constraints = PedagogicalConstraints(
                    revealFullSolution = true,
                    allowedBoardActions = setOf(
                        BoardActionType.REVEAL_ANSWER,
                        BoardActionType.SHOW_STEP,
                        BoardActionType.WAIT_FOR_STUDENT,
                    ),
                ),
                nextExpectedInput = ExpectedInput.CONFIRMATION,
            ),
            response = response,
        ).valueOrFail()

        assertTrue(batch.actions.any { action -> action is BoardAction.RevealAnswer })
        assertFalse(batch.actions.any { action -> action is BoardAction.ShowStep })
        assertEquals(3, batch.actions.size)
        assertTrue(batch.requiresStudentAction)
    }

    @Test
    fun `falls back to text when no step is allowed`() {
        val controller = controller()
        val response = ValidatedResponse(
            draft = CoreTestData.draft(
                answer = "Une réponse courte.",
                steps = emptyList(),
                citations = emptyList(),
            ),
            citations = emptyList(),
        )

        val batch = controller.build(
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
            decision = CoreTestData.decision(
                strategy = PedagogicalStrategy.EXPLAIN,
                constraints = PedagogicalConstraints(
                    allowedBoardActions = setOf(BoardActionType.SHOW_TEXT),
                ),
                nextExpectedInput = ExpectedInput.NONE,
            ),
            response = response,
        ).valueOrFail()

        assertEquals(
            listOf(
                BoardActionType.CLEAR_BOARD,
                BoardActionType.SHOW_TEXT,
                BoardActionType.SHOW_TEXT,
            ),
            batch.actions.map { action -> action.type },
        )
        assertFalse(batch.requiresStudentAction)
    }

    @Test
    fun `keeps the student wait when the board action budget is small`() {
        val controller = controller(OrchestratorConfig(maxBoardActions = 3))
        val response = ValidatedResponse(
            draft = CoreTestData.draft(
                steps = (1..5).map { index -> "Étape $index" },
                followUpQuestion = "À toi !",
            ),
            citations = emptyList(),
        )

        val batch = controller.build(
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
            decision = CoreTestData.decision(
                constraints = PedagogicalConstraints(
                    allowedBoardActions = setOf(
                        BoardActionType.SHOW_TEXT,
                        BoardActionType.SHOW_STEP,
                        BoardActionType.WAIT_FOR_STUDENT,
                    ),
                ),
                nextExpectedInput = ExpectedInput.ANSWER,
            ),
            response = response,
        ).valueOrFail()

        assertEquals(3, batch.actions.size)
        assertTrue(batch.actions.any { action -> action is BoardAction.WaitForStudent })
        assertTrue(batch.requiresStudentAction)
    }

    @Test
    fun `only clears the board when no board action is allowed`() {
        val controller = controller()
        val response = ValidatedResponse(
            draft = CoreTestData.draft(steps = listOf("Étape")),
            citations = emptyList(),
        )

        val batch = controller.build(
            session = NeutralFixtures.session,
            lesson = NeutralFixtures.lesson,
            decision = CoreTestData.decision(
                constraints = PedagogicalConstraints(allowedBoardActions = emptySet()),
                nextExpectedInput = ExpectedInput.ANSWER,
            ),
            response = response,
        ).valueOrFail()

        assertEquals(1, batch.actions.size)
        assertEquals(BoardActionType.CLEAR_BOARD, batch.actions.single().type)
        assertFalse(batch.requiresStudentAction)
    }

    private fun controller(
        config: OrchestratorConfig = OrchestratorConfig(),
    ): DeterministicBlackboardController = DeterministicBlackboardController(
        idGenerator = SequentialIdGenerator(),
        clock = FixedClock(),
        config = config,
    )
}
