package bi.mwalimu.orchestrator.core.common

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction

internal fun <T> coreFailure(
    code: OrchestratorErrorCode,
    debugMessage: String? = null,
    recoverable: Boolean = true,
    recommendedAction: RecoveryAction = RecoveryAction.NONE,
): OrchestratorResult<T> = OrchestratorResult.Failure(
    OrchestratorError(
        code = code,
        recoverable = recoverable,
        userMessageKey = "error.${code.name.lowercase()}",
        recommendedAction = recommendedAction,
        debugMessage = debugMessage,
    ),
)
