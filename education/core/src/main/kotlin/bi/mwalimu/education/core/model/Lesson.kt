package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class LessonContentLanguages(
    val target: LanguageTag,
    val instruction: LanguageTag,
)

@Serializable
data class BoardAction(
    val action: BoardActionType,
    val payload: JsonObject,
)

@Serializable
data class Activity(
    @SerialName("activity_id") val activityId: ActivityId,
    val title: String,
    val instructions: String,
    val language: LanguageTag,
    @SerialName("estimated_duration_minutes") val estimatedDurationMinutes: Int,
    @SerialName("board_actions") val boardActions: List<BoardAction> = emptyList(),
    @SerialName("resource_ids") val resourceIds: List<ResourceId> = emptyList(),
    @SerialName("exercise_ids") val exerciseIds: List<ExerciseId> = emptyList(),
    @SerialName("teacher_notes") val teacherNotes: String? = null,
    val status: LifecycleStatus,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)

@Serializable
data class LessonAssessment(
    @SerialName("assessment_id") val assessmentId: AssessmentId,
    val title: String,
    val type: AssessmentType,
    @SerialName("exercise_ids") val exerciseIds: List<ExerciseId>,
    @SerialName("passing_score") val passingScore: Int,
    val status: LifecycleStatus,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)

@Serializable
data class Remediation(
    val text: String,
    @SerialName("resource_ids") val resourceIds: List<ResourceId> = emptyList(),
    val status: LifecycleStatus,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)

@Serializable
data class LessonMetadata(
    val author: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("validation_notes") val validationNotes: List<String> = emptyList(),
)

@Serializable
data class Lesson(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("lesson_id") val lessonId: LessonId,
    @SerialName("module_id") val moduleId: ModuleId,
    val country: String,
    val grade: String,
    val subject: String,
    val language: LanguageTag,
    @SerialName("content_languages") val contentLanguages: LessonContentLanguages,
    val title: String,
    val description: String,
    @SerialName("sequence_id") val sequenceId: SequenceId,
    val order: Int,
    val status: LifecycleStatus,
    @SerialName("source_type") val sourceType: SourceType,
    val version: SemVer,
    @SerialName("pedagogical_stage") val pedagogicalStage: PedagogicalStage,
    @SerialName("estimated_duration_minutes") val estimatedDurationMinutes: Int,
    val objectives: List<Objective>,
    @SerialName("competency_ids") val competencyIds: List<CompetencyId>,
    val prerequisites: List<Prerequisite> = emptyList(),
    val materials: List<String> = emptyList(),
    val content: List<ContentBlock>,
    val activities: List<Activity>,
    @SerialName("resource_ids") val resourceIds: List<ResourceId> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val assessment: LessonAssessment? = null,
    val remediation: Remediation? = null,
    val metadata: LessonMetadata,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)
