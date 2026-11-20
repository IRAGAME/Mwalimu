package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ModuleAssessment(
    @SerialName("assessment_id") val assessmentId: AssessmentId,
    @SerialName("module_id") val moduleId: ModuleId,
    @SerialName("lesson_ids") val lessonIds: List<LessonId>,
    val title: String,
    val type: AssessmentType,
    @SerialName("exercise_ids") val exerciseIds: List<ExerciseId>,
    @SerialName("passing_score") val passingScore: Int,
    @SerialName("competency_ids") val competencyIds: List<CompetencyId>,
    val availability: AssessmentAvailability,
    @SerialName("planned_exercise_count") val plannedExerciseCount: Int? = null,
    val instructions: String,
    val status: LifecycleStatus,
    @SerialName("source_type") val sourceType: SourceType,
    @SerialName("validation_note") val validationNote: String? = null,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)

@Serializable
data class AssessmentsManifest(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("module_id") val moduleId: ModuleId,
    val assessments: List<ModuleAssessment>,
)
