package bi.mwalimu.orchestrator.event

import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.SessionId
import java.time.Instant

enum class OrchestratorEventType {
    SESSION_CREATED,
    SESSION_SAVED,
    SESSION_PAUSED,
    SESSION_RESUMED,
    SESSION_CLOSED,
    INPUT_NORMALIZED,
    INTENT_DETECTED,
    CONTEXT_BUILT,
    RETRIEVAL_COMPLETED,
    PEDAGOGICAL_DECISION_MADE,
    PROMPT_BUILT,
    GENERATION_STARTED,
    GENERATION_COMPLETED,
    RESPONSE_VALIDATED,
    RESPONSE_REJECTED,
    FALLBACK_USED,
    BOARD_ACTIONS_PRODUCED,
    ERROR,
}

data class OrchestratorEvent(
    val eventId: String,
    val type: OrchestratorEventType,
    val sessionId: SessionId? = null,
    val requestId: RequestId? = null,
    val occurredAt: Instant,
    val attributes: Map<String, String> = emptyMap(),
    val errorCode: OrchestratorErrorCode? = null,
)
