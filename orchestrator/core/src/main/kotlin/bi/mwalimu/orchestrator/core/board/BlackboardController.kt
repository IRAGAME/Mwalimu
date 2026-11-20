package bi.mwalimu.orchestrator.core.board

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.BoardAction
import bi.mwalimu.orchestrator.model.BoardActionBatch
import bi.mwalimu.orchestrator.model.BoardActionId
import bi.mwalimu.orchestrator.model.BoardActionSource
import bi.mwalimu.orchestrator.model.BoardActionType
import bi.mwalimu.orchestrator.model.BoardBatchId
import bi.mwalimu.orchestrator.model.BoardTextStyle
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.Lesson
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.ValidatedResponse
import bi.mwalimu.orchestrator.spi.Clock
import bi.mwalimu.orchestrator.spi.IdGenerator

interface BlackboardController {
    fun build(
        session: SessionSnapshot,
        lesson: Lesson?,
        decision: PedagogicalDecision,
        response: ValidatedResponse,
    ): OrchestratorResult<BoardActionBatch>
}

/**
 * Traduit une réponse validée en actions de tableau.
 *
 * Le contrôleur ne génère aucun contenu pédagogique : il ne fait que choisir
 * des actions autorisées par la décision pédagogique et les ordonner. Les
 * actions issues du modèle sont marquées [BoardActionSource.MODEL] ; le titre
 * de leçon vient de [BoardActionSource.LESSON_CONTENT] et les actions de
 * contrôle de [BoardActionSource.SYSTEM].
 */
class DeterministicBlackboardController(
    private val idGenerator: IdGenerator,
    private val clock: Clock,
    private val config: OrchestratorConfig = OrchestratorConfig(),
) : BlackboardController {

    override fun build(
        session: SessionSnapshot,
        lesson: Lesson?,
        decision: PedagogicalDecision,
        response: ValidatedResponse,
    ): OrchestratorResult<BoardActionBatch> {
        val actions = mutableListOf<BoardAction>()
        var order = 1

        fun nextActionId(): BoardActionId = BoardActionId(idGenerator.newId("board-action"))
        fun nextOrder(): Int = order++

        actions += BoardAction.ClearBoard(
            actionId = nextActionId(),
            order = nextOrder(),
            source = BoardActionSource.SYSTEM,
        )

        val allowed = decision.constraints.allowedBoardActions
        if (lesson != null && BoardActionType.SHOW_TEXT in allowed) {
            actions += BoardAction.ShowText(
                actionId = nextActionId(),
                order = nextOrder(),
                source = BoardActionSource.LESSON_CONTENT,
                text = lesson.title,
                style = BoardTextStyle.TITLE,
            )
        }

        var answerRepresented = false
        if (
            decision.strategy == PedagogicalStrategy.CORRECT &&
            decision.constraints.revealFullSolution &&
            BoardActionType.REVEAL_ANSWER in allowed
        ) {
            actions += BoardAction.RevealAnswer(
                actionId = nextActionId(),
                order = nextOrder(),
                source = BoardActionSource.MODEL,
                answer = response.draft.answer,
            )
            answerRepresented = true
        }

        val steps = response.draft.steps
        if (steps.isNotEmpty() && BoardActionType.SHOW_STEP in allowed) {
            steps.forEachIndexed { index, step ->
                actions += BoardAction.ShowStep(
                    actionId = nextActionId(),
                    order = nextOrder(),
                    source = BoardActionSource.MODEL,
                    stepId = "step-${index + 1}",
                    title = "Étape ${index + 1}",
                    body = step,
                )
            }
        } else if (!answerRepresented && BoardActionType.SHOW_STEP in allowed) {
            actions += BoardAction.ShowStep(
                actionId = nextActionId(),
                order = nextOrder(),
                source = BoardActionSource.MODEL,
                stepId = "step-1",
                title = "Explication",
                body = response.draft.answer,
            )
        } else if (!answerRepresented && BoardActionType.SHOW_TEXT in allowed) {
            actions += BoardAction.ShowText(
                actionId = nextActionId(),
                order = nextOrder(),
                source = BoardActionSource.MODEL,
                text = response.draft.answer,
                style = BoardTextStyle.BODY,
            )
        }

        if (
            decision.nextExpectedInput != ExpectedInput.NONE &&
            BoardActionType.WAIT_FOR_STUDENT in allowed
        ) {
            actions += BoardAction.WaitForStudent(
                actionId = nextActionId(),
                order = nextOrder(),
                source = BoardActionSource.SYSTEM,
                prompt = response.draft.followUpQuestion ?: "À toi de répondre.",
                expectedInput = decision.nextExpectedInput,
            )
        }

        val limited = limit(actions)
        return OrchestratorResult.Success(
            BoardActionBatch(
                batchId = BoardBatchId(idGenerator.newId("board-batch")),
                sessionId = session.sessionId,
                actions = limited,
                requiresStudentAction = limited.any { action -> action is BoardAction.WaitForStudent },
                createdAt = clock.now(),
            ),
        )
    }

    private fun limit(actions: List<BoardAction>): List<BoardAction> {
        val max = config.maxBoardActions.coerceAtLeast(1)
        if (actions.size <= max) return actions

        val wait = actions.lastOrNull { action -> action is BoardAction.WaitForStudent }
        val optional = actions.filterNot { action -> action is BoardAction.WaitForStudent }
        return if (wait != null && max > 1) {
            (optional.take(max - 1) + wait).sortedBy { action -> action.order }
        } else {
            actions.take(max)
        }
    }
}
