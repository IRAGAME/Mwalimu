package bi.mwalimu.orchestrator.model

data class EducationCoreCapabilities(
    val coreVersion: String,
    val apiVersion: String,
    val supportedLanguages: Set<LanguageCode>,
    val supportedGrades: Set<GradeLevel>,
    val supportsSearch: Boolean = true,
    val supportsExercises: Boolean = true,
    val supportsResources: Boolean = true,
)

enum class CurriculumContentType {
    MODULE,
    LESSON,
    EXERCISE,
    ASSESSMENT,
    COMPETENCY,
    RESOURCE,
}

data class CurriculumFilters(
    val country: String? = null,
    val grade: GradeLevel? = null,
    val subjectId: SubjectId? = null,
    val moduleId: ModuleId? = null,
    val lessonId: LessonId? = null,
    val contentTypes: Set<CurriculumContentType> = emptySet(),
    val resourceTypes: Set<ResourceType> = emptySet(),
    val validationStatuses: Set<ValidationStatus> = setOf(ValidationStatus.VALIDATED),
)

data class CurriculumSearchRequest(
    val query: String,
    val filters: CurriculumFilters = CurriculumFilters(),
    val language: LanguageCode,
    val limit: Int = 10,
)

data class SearchHit(
    val passageId: PassageId,
    val resourceId: ResourceId,
    val lessonId: LessonId? = null,
    val title: String,
    val excerpt: String,
    val score: Double,
    val language: LanguageCode,
    val validationStatus: ValidationStatus,
    val locator: String? = null,
    val provenance: Provenance,
)

data class CurriculumSearchResult(
    val hits: List<SearchHit>,
    val coreVersion: String,
)

data class LearningResource(
    val resourceId: ResourceId,
    val type: ResourceType,
    val title: String,
    val localAssetId: String? = null,
    val mimeType: String? = null,
    val language: LanguageCode,
    val validationStatus: ValidationStatus,
    val provenance: Provenance,
)
