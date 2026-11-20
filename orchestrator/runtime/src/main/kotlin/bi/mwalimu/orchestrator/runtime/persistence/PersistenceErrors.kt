package bi.mwalimu.orchestrator.runtime.persistence

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction

internal fun persistenceFailure(
    debugMessage: String,
    recoverable: Boolean = true,
    recommendedAction: RecoveryAction = RecoveryAction.CREATE_NEW_SESSION,
): OrchestratorResult<Nothing> = OrchestratorResult.Failure(
    OrchestratorError(
        code = OrchestratorErrorCode.PERSISTENCE_FAILED,
        recoverable = recoverable,
        userMessageKey = "error.persistence_failed",
        recommendedAction = recommendedAction,
        debugMessage = debugMessage,
    ),
)
