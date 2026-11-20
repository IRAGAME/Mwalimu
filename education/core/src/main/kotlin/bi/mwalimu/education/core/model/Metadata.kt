package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ModuleMetadata(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("module_id") val moduleId: ModuleId,
    val version: SemVer,
    val description: String,
    @SerialName("general_objectives") val generalObjectives: List<Objective>,
    val competencies: List<CompetencyRef>,
    val prerequisites: List<Prerequisite>,
    @SerialName("target_audience") val targetAudience: String,
    @SerialName("pedagogical_approach") val pedagogicalApproach: String,
    val sources: List<Reference>,
    val authors: List<Author>,
    val license: License,
    @SerialName("version_history") val versionHistory: List<VersionEntry>,
    val validation: ValidationSummary,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class Author(
    val name: String,
    val role: AuthorRole,
    val affiliation: String? = null,
)

@Serializable
data class License(
    val name: String,
    val url: String? = null,
    @SerialName("allows_redistribution") val allowsRedistribution: Boolean,
)

@Serializable
data class VersionEntry(
    val version: SemVer,
    val date: String,
    val changes: String,
    val author: String,
)

@Serializable
data class ValidationSummary(
    val technical: ValidationState,
    val pedagogical: ValidationState,
    val linguistic: ValidationState,
    val notes: List<String> = emptyList(),
)
