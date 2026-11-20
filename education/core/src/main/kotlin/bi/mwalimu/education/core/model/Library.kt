package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Library(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("library_version") val libraryVersion: String,
    @SerialName("generated_at") val generatedAt: String,
    val modules: List<LibraryEntry>,
)

@Serializable
data class LibraryEntry(
    @SerialName("module_id") val moduleId: ModuleId,
    val version: SemVer,
    val status: LifecycleStatus,
    val path: RelativePath,
    val checksum: Sha256? = null,
)
