package bi.mwalimu.orchestrator.model

data class DraftCitation(
    val resourceId: String,
    val passageId: String? = null,
    val quote: String? = null,
)

data class TutorDraft(
    val answer: String,
    val steps: List<String> = emptyList(),
    val citations: List<DraftCitation> = emptyList(),
    val followUpQuestion: String? = null,
    val confidence: DraftConfidence = DraftConfidence.MEDIUM,
)

data class ValidationIssue(
    val stage: ValidationStage,
    val code: String,
    val message: String,
    val severity: ValidationSeverity,
    val retryable: Boolean = false,
)

data class ValidationReport(
    val passed: Boolean,
    val action: ValidationAction,
    val issues: List<ValidationIssue> = emptyList(),
    val attempts: Int = 1,
)

data class ValidatedResponse(
    val draft: TutorDraft,
    val citations: List<Citation>,
    val warnings: List<TutorWarning> = emptyList(),
)
