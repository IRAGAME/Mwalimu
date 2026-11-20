package bi.mwalimu.orchestrator.model

data class EvidencePassage(
    val passageId: PassageId,
    val resourceId: ResourceId,
    val lessonId: LessonId? = null,
    val title: String,
    val text: String,
    val language: LanguageCode,
    val validationStatus: ValidationStatus,
    val locator: String? = null,
    val score: Double,
    val provenance: Provenance,
)

data class EvidenceBundle(
    val query: String,
    val passages: List<EvidencePassage> = emptyList(),
    val coreVersion: String? = null,
    val candidatesCount: Int = 0,
    val excludedCount: Int = 0,
)
