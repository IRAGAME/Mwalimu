package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EducationModule(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("module_id") val moduleId: ModuleId,
    val title: String,
    val description: String,
    val country: String,
    @SerialName("education_system") val educationSystem: String,
    @SerialName("education_level") val educationLevel: String,
    val grade: String,
    @SerialName("grade_label") val gradeLabel: String,
    val subject: String,
    @SerialName("subject_label") val subjectLabel: String,
    val languages: ModuleLanguages,
    val version: SemVer,
    val status: LifecycleStatus,
    @SerialName("source_type") val sourceType: SourceType,
    val aliases: ModuleAliases? = null,
    val curriculum: Curriculum? = null,
    val sequences: List<Sequence>,
    val lessons: List<ModuleLessonRef>,
    @SerialName("metadata_path") val metadataPath: RelativePath,
    @SerialName("resources_manifest") val resourcesManifest: RelativePath,
    @SerialName("assessments_manifest") val assessmentsManifest: RelativePath,
    @SerialName("validation_report_path") val validationReportPath: RelativePath,
    val counts: ModuleCounts,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("source_references_manifest") val sourceReferencesManifest: RelativePath? = null,
)

@Serializable
data class ModuleLanguages(
    val content: LanguageTag,
    val instruction: LanguageTag,
    val metadata: LanguageTag,
)

@Serializable
data class ModuleAliases(
    val grade: List<String> = emptyList(),
    val subject: List<String> = emptyList(),
)

@Serializable
data class Curriculum(
    val reference: String,
    val verified: Boolean,
    val notes: String? = null,
)

@Serializable
data class Sequence(
    @SerialName("sequence_id") val sequenceId: SequenceId,
    val title: String,
    val order: Int,
    @SerialName("lesson_ids") val lessonIds: List<LessonId>,
    val status: LifecycleStatus? = null,
)

@Serializable
data class ModuleLessonRef(
    @SerialName("lesson_id") val lessonId: LessonId,
    val title: String,
    @SerialName("sequence_id") val sequenceId: SequenceId,
    val order: Int,
    val availability: Availability,
    val status: LifecycleStatus,
    val path: RelativePath? = null,
    @SerialName("estimated_duration_minutes") val estimatedDurationMinutes: Int,
)

@Serializable
data class ModuleCounts(
    @SerialName("lessons_total") val lessonsTotal: Int,
    @SerialName("lessons_available") val lessonsAvailable: Int,
    @SerialName("lessons_planned") val lessonsPlanned: Int,
    val resources: Int,
    val exercises: Int,
    val assessments: Int,
)
