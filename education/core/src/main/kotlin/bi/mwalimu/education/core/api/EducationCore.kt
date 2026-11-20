package bi.mwalimu.education.core.api

import bi.mwalimu.education.core.model.EducationModule
import bi.mwalimu.education.core.model.Exercise
import bi.mwalimu.education.core.model.ExerciseId
import bi.mwalimu.education.core.model.Lesson
import bi.mwalimu.education.core.model.LessonId
import bi.mwalimu.education.core.model.Library
import bi.mwalimu.education.core.model.LifecycleStatus
import bi.mwalimu.education.core.model.ModuleId
import bi.mwalimu.education.core.model.ModuleLessonRef
import bi.mwalimu.education.core.model.Progress
import bi.mwalimu.education.core.model.Resource
import bi.mwalimu.education.core.model.ResourceId
import bi.mwalimu.education.core.model.SequenceId
import bi.mwalimu.education.core.model.ValidationReport
import bi.mwalimu.education.core.validation.ValidationIssue

/**
 * Public, read-mostly API of MWALIMU EDUCATION CORE.
 *
 * The API is intentionally independent from any AI engine, network service or
 * Android type. The optional AI engine may read lessons, resources, exercises
 * and search results; it can never change content, statuses or validation axes.
 * saveProgress() belongs to the trusted host application only.
 */
interface EducationCore {
    fun library(): Library

    fun module(moduleId: ModuleId): EducationModule?

    fun lesson(lessonId: LessonId): LessonResult

    fun resource(resourceId: ResourceId): ResourceResult

    fun exercise(exerciseId: ExerciseId): Exercise?

    fun search(query: String, filters: SearchFilters = SearchFilters()): List<SearchHit>

    fun progress(lessonId: LessonId): Progress?

    fun saveProgress(progress: Progress): Result<Unit>

    fun validationReport(moduleId: ModuleId): ValidationReport?
}

data class SearchFilters(
    val country: String? = null,
    val grade: String? = null,
    val subject: String? = null,
    val moduleId: ModuleId? = null,
    val statuses: Set<LifecycleStatus> = emptySet(),
    val types: Set<SearchContentType> = emptySet(),
    val language: String? = null,
)

enum class SearchContentType {
    MODULE,
    LESSON,
    EXERCISE,
    ASSESSMENT,
    COMPETENCY,
    RESOURCE,
}

data class SearchHit(
    val moduleId: ModuleId,
    val lessonId: LessonId?,
    val title: String,
    val excerpt: String,
    val score: Double,
    val type: SearchContentType = SearchContentType.LESSON,
    val contentId: String? = null,
)

data class LessonSummary(
    val lessonId: LessonId,
    val moduleId: ModuleId,
    val title: String,
    val sequenceId: SequenceId,
    val order: Int,
    val status: LifecycleStatus,
    val estimatedDurationMinutes: Int,
) {
    companion object {
        fun from(moduleId: ModuleId, ref: ModuleLessonRef): LessonSummary = LessonSummary(
            lessonId = ref.lessonId,
            moduleId = moduleId,
            title = ref.title,
            sequenceId = ref.sequenceId,
            order = ref.order,
            status = ref.status,
            estimatedDurationMinutes = ref.estimatedDurationMinutes,
        )
    }
}

sealed interface ResourceState {
    data class Available(val resource: Resource) : ResourceState
    data class Missing(val resourceId: ResourceId) : ResourceState
    data class Invalid(val resourceId: ResourceId, val errors: List<ValidationIssue>) : ResourceState
}

sealed interface LessonResult {
    data class Available(
        val lesson: Lesson,
        val resources: List<ResourceState>,
    ) : LessonResult

    data class Planned(val summary: LessonSummary) : LessonResult

    data class Missing(val lessonId: LessonId) : LessonResult

    data class Invalid(
        val lessonId: LessonId,
        val errors: List<ValidationIssue>,
    ) : LessonResult

    data class NotAvailable(
        val lessonId: LessonId,
        val reason: String,
    ) : LessonResult
}

sealed interface ResourceResult {
    data class Available(val resource: Resource) : ResourceResult
    data class Missing(val resourceId: ResourceId) : ResourceResult
    data class Invalid(val resourceId: ResourceId, val errors: List<ValidationIssue>) : ResourceResult
}

class EducationCoreException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
