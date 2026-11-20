package bi.mwalimu.orchestrator.model

data class IntentCandidate(
    val intent: IntentType,
    val confidence: Float,
    val reasonCode: String,
)

data class IntentResult(
    val intent: IntentType,
    val confidence: Float,
    val source: IntentSource,
    val candidates: List<IntentCandidate> = emptyList(),
    val clarificationNeeded: Boolean = false,
    val clarificationQuestion: String? = null,
)
