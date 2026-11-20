package bi.mwalimu.orchestrator.error

enum class OrchestratorErrorCode {
    EDUCATION_CORE_UNAVAILABLE,
    AI_ENGINE_UNAVAILABLE,
    GENERATION_TIMEOUT,
    UNKNOWN_INTENT,
    CONTEXT_LIMIT_EXCEEDED,
    RESOURCE_NOT_FOUND,
    RESPONSE_INVALID,
    LANGUAGE_NOT_SUPPORTED,
    SESSION_NOT_FOUND,
    PEDAGOGICAL_VALIDATION_FAILED,
    INVALID_REQUEST,
    PERSISTENCE_FAILED,
    CANCELLED,
    INTERNAL_ERROR,
}

enum class RecoveryAction {
    NONE,
    RETRY,
    USE_CACHED_LESSON,
    ASK_CLARIFICATION,
    FALLBACK_TO_SOURCE,
    REDUCE_CONTEXT,
    REQUEST_OTHER_TOPIC,
    CREATE_NEW_SESSION,
    SHOW_GENERIC_MESSAGE,
}

data class OrchestratorError(
    val code: OrchestratorErrorCode,
    val recoverable: Boolean,
    val userMessageKey: String,
    val recommendedAction: RecoveryAction = RecoveryAction.NONE,
    val debugMessage: String? = null,
    val retryAfterMillis: Long? = null,
)

sealed interface OrchestratorResult<out T> {
    data class Success<T>(val value: T) : OrchestratorResult<T>
    data class Failure(val error: OrchestratorError) : OrchestratorResult<Nothing>
}
