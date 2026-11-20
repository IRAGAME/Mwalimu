package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ValidationCheck(
    val code: String,
    val status: ValidationState,
    val message: String,
    val path: RelativePath? = null,
)

@Serializable
data class ValidationAxis(
    val status: ValidationState,
    val checks: List<ValidationCheck> = emptyList(),
)

@Serializable
data class ValidationGenerator(
    val name: String,
    val version: SemVer,
)

@Serializable
data class ValidationReport(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("module_id") val moduleId: ModuleId,
    @SerialName("module_version") val moduleVersion: SemVer,
    @SerialName("generated_at") val generatedAt: String,
    val generator: ValidationGenerator,
    val technical: ValidationAxis,
    val pedagogical: ValidationAxis,
    val linguistic: ValidationAxis,
    val summary: String,
)
