package bi.mwalimu.orchestrator.runtime

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction

/**
 * Erreur structurée du runtime.
 *
 * Le runtime ne doit jamais exposer une exception Android, SQLite ou
 * kotlinx.serialization à l'interface publique.
 */
internal fun <T> runtimeFailure(
    code: OrchestratorErrorCode,
    debugMessage: String? = null,
    recoverable: Boolean = true,
    userMessageKey: String = "error.${code.name.lowercase()}",
    recommendedAction: RecoveryAction = RecoveryAction.NONE,
): OrchestratorResult<T> = OrchestratorResult.Failure(
    OrchestratorError(
        code = code,
        recoverable = recoverable,
        userMessageKey = userMessageKey,
        recommendedAction = recommendedAction,
        debugMessage = debugMessage,
    ),
)
