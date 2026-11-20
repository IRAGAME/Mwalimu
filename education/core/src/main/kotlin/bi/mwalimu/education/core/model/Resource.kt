package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ResourceTechnical(
    val width: Int? = null,
    val height: Int? = null,
    @SerialName("sample_rate_hz") val sampleRateHz: Int? = null,
    val channels: Int? = null,
)

@Serializable
data class ResourceValidation(
    val linguistic: ValidationState,
    val technical: ValidationState,
    val notes: List<String> = emptyList(),
)

@Serializable
data class Resource(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("resource_id") val resourceId: ResourceId,
    @SerialName("module_id") val moduleId: ModuleId,
    @SerialName("lesson_ids") val lessonIds: List<LessonId>,
    val type: ResourceType,
    val name: String,
    val description: String,
    val language: LanguageTag,
    @SerialName("relative_path") val relativePath: RelativePath,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("size_bytes") val sizeBytes: Long,
    val sha256: Sha256? = null,
    val availability: ResourceAvailability,
    val status: ResourceStatus,
    @SerialName("source_type") val sourceType: ResourceSourceType,
    @SerialName("alt_text") val altText: String? = null,
    @SerialName("duration_ms") val durationMs: Long? = null,
    val technical: ResourceTechnical? = null,
    val validation: ResourceValidation,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    val version: SemVer? = null,
    val rights: ContentRights? = null,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)

@Serializable
data class ResourcesManifest(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("module_id") val moduleId: ModuleId,
    val resources: List<Resource>,
)
