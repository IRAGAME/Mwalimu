package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PackageEntrypoints(
    val module: String,
    val metadata: String,
)

@Serializable
data class PackageFile(
    val path: RelativePath,
    @SerialName("size_bytes") val sizeBytes: Long,
    val sha256: Sha256,
)

@Serializable
enum class SignatureAlgorithm {
    ED25519,
    RSA_PSS_SHA256,
}

@Serializable
data class PackageSignature(
    val algorithm: SignatureAlgorithm,
    @SerialName("key_id") val keyId: String,
    val value: String,
)

@Serializable
data class PackageManifest(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("package_format") val packageFormat: String,
    @SerialName("package_version") val packageVersion: SemVer,
    @SerialName("module_id") val moduleId: ModuleId,
    @SerialName("module_version") val moduleVersion: SemVer,
    @SerialName("created_at") val createdAt: String,
    @SerialName("created_by") val createdBy: String,
    @SerialName("min_core_version") val minCoreVersion: SemVer,
    val entrypoints: PackageEntrypoints,
    val files: List<PackageFile>,
    val signature: PackageSignature? = null,
)
