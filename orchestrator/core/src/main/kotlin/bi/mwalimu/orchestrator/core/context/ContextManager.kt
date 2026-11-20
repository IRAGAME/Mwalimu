package bi.mwalimu.orchestrator.core.context

import bi.mwalimu.orchestrator.core.common.TokenEstimator
import bi.mwalimu.orchestrator.core.common.coreFailure
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.ContextBudget
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.IntentResult
import bi.mwalimu.orchestrator.model.LearnerProfile
import bi.mwalimu.orchestrator.model.Lesson
import bi.mwalimu.orchestrator.model.NormalizedInput
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.SessionContext
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.TurnContext

interface ContextManager {
    suspend fun build(
        input: NormalizedInput,
        intent: IntentResult,
        profile: LearnerProfile,
        session: SessionSnapshot,
        lesson: Lesson? = null,
    ): OrchestratorResult<TurnContext>
}

/**
 * Assemble le contexte du tour et applique un budget déterministe.
 *
 * L'historique le plus ancien est supprimé en premier. Si le minimum
 * indispensable dépasse encore le budget, une erreur structurée est renvoyée.
 */
class BudgetedContextManager(
    private val config: OrchestratorConfig = OrchestratorConfig(),
) : ContextManager {

    override suspend fun build(
        input: NormalizedInput,
        intent: IntentResult,
        profile: LearnerProfile,
        session: SessionSnapshot,
        lesson: Lesson?,
    ): OrchestratorResult<TurnContext> {
        if (input.sessionId != session.sessionId || input.studentId != session.studentId) {
            return coreFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "Input, profile and session identifiers do not match.",
                recommendedAction = RecoveryAction.NONE,
            )
        }
        if (profile.studentId != session.studentId) {
            return coreFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "Learner profile does not belong to the session student.",
                recommendedAction = RecoveryAction.NONE,
            )
        }
        if (session.status == SessionStatus.CLOSED) {
            return coreFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "Cannot build context for a closed session.",
                recommendedAction = RecoveryAction.CREATE_NEW_SESSION,
            )
        }

        val budget = ContextBudget(
            maxInputTokens = config.maxInputTokens,
            maxHistoryTurns = config.maxHistoryTurns,
            maxEvidenceCharacters = config.maxEvidenceCharacters,
            reservedOutputTokens = config.reservedOutputTokens,
        )
        val summaryTokens = session.conversationSummary?.let { summary ->
            TokenEstimator.estimate(summary.text)
        } ?: 0
        val mandatoryTokens = input.estimatedTokens +
            estimateLessonTokens(lesson) +
            summaryTokens +
            CONTEXT_OVERHEAD_TOKENS

        if (mandatoryTokens > budget.maxInputTokens) {
            return contextLimitFailure(mandatoryTokens)
        }

        val candidates = session.recentTurns
            .takeLast(budget.maxHistoryTurns)
            .toMutableList()
        var historyTokens = estimateHistoryTokens(candidates)

        while (candidates.isNotEmpty() && mandatoryTokens + historyTokens > budget.maxInputTokens) {
            candidates.removeAt(0)
            historyTokens = estimateHistoryTokens(candidates)
        }

        val estimatedTokensUsed = mandatoryTokens + historyTokens
        if (estimatedTokensUsed > budget.maxInputTokens) {
            return contextLimitFailure(estimatedTokensUsed)
        }

        val sessionContext = SessionContext(
            sessionId = session.sessionId,
            studentId = session.studentId,
            status = session.status,
            language = session.language,
            currentModuleId = session.currentModuleId,
            currentLessonId = session.currentLessonId,
            currentActivityId = session.currentActivityId,
            currentExerciseId = session.currentExerciseId,
            currentObjectiveId = session.learningState.targetObjectiveId,
            learningState = session.learningState,
        )

        return OrchestratorResult.Success(
            TurnContext(
                normalizedInput = input,
                intent = intent,
                learnerProfile = profile,
                session = sessionContext,
                recentConversation = candidates.toList(),
                conversationSummary = session.conversationSummary,
                lesson = lesson,
                budget = budget,
                estimatedTokensUsed = estimatedTokensUsed,
            ),
        )
    }

    private fun estimateLessonTokens(lesson: Lesson?): Int {
        if (lesson == null) return 0
        return TokenEstimator.estimateAll(
            buildList {
                add(lesson.title)
                add(lesson.summary)
                lesson.objectives.forEach { objective -> add(objective.description) }
            },
        )
    }

    private fun estimateHistoryTokens(turns: List<ConversationTurn>): Int =
        TokenEstimator.estimateAll(turns.map { turn -> turn.text })

    private fun contextLimitFailure(tokens: Int): OrchestratorResult<TurnContext> = coreFailure(
        code = OrchestratorErrorCode.CONTEXT_LIMIT_EXCEEDED,
        debugMessage = "Estimated context tokens $tokens exceed budget ${config.maxInputTokens}.",
        recommendedAction = RecoveryAction.REDUCE_CONTEXT,
    )

    private companion object {
        const val CONTEXT_OVERHEAD_TOKENS = 32
    }
}
