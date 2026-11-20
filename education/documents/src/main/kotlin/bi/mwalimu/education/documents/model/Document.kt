package bi.mwalimu.education.documents.model

import bi.mwalimu.education.core.model.ContentRights
import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.LanguageTag
import bi.mwalimu.education.core.model.SchemaVersion
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.Sha256
import bi.mwalimu.education.core.model.SourceValidationStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class DocumentType {
    CURRICULUM,
    TEXTBOOK,
    TEACHER_GUIDE,
    PEDAGOGICAL_REFERENCE,
    PROGRAM,
    TRAINING_MANUAL,
    ASSESSMENT_GUIDE,
    OTHER,
}

@Serializable
enum class DocumentFormat {
    PDF,
    DOCX,
    PPTX,
    TXT,
    JPG,
    PNG,
}

@Serializable
enum class DocumentStatus {
    ACTIVE,
    ARCHIVED,
}

@Serializable
data class DocumentVersionRecord(
    val version: SemVer,
    @SerialName("imported_at") val importedAt: String,
    @SerialName("original_filename") val originalFilename: String,
    @SerialName("relative_path") val relativePath: String,
    @SerialName("mime_type") val mimeType: String,
    @SerialName("size_bytes") val sizeBytes: Long,
    val sha256: Sha256,
    val notes: String? = null,
)

/**
 * Immutable metadata for a source document. The original bytes live under
 * versions/<version>/original and are never rewritten when a new version is
 * imported.
 */
@Serializable
data class DocumentRecord(
    @SerialName("schema_version") val schemaVersion: SchemaVersion,
    @SerialName("document_id") val documentId: DocumentId,
    val title: String,
    @SerialName("document_type") val documentType: DocumentType,
    val format: DocumentFormat,
    val language: LanguageTag,
    val country: String? = null,
    @SerialName("education_level") val educationLevel: String? = null,
    val grade: String? = null,
    val subject: String? = null,
    val author: String? = null,
    val publisher: String? = null,
    @SerialName("source_institution") val sourceInstitution: String? = null,
    val rights: ContentRights,
    @SerialName("current_version") val currentVersion: SemVer,
    val versions: List<DocumentVersionRecord>,
    val status: DocumentStatus,
    @SerialName("validation_status") val validationStatus: SourceValidationStatus,
    @SerialName("imported_at") val importedAt: String,
    @SerialName("imported_by") val importedBy: String? = null,
    val origin: String? = null,
    @SerialName("archived_at") val archivedAt: String? = null,
    val notes: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class DocumentSummary(
    @SerialName("document_id") val documentId: DocumentId,
    val title: String,
    @SerialName("document_type") val documentType: DocumentType,
    val format: DocumentFormat,
    val language: LanguageTag,
    val status: DocumentStatus,
    @SerialName("validation_status") val validationStatus: SourceValidationStatus,
    @SerialName("current_version") val currentVersion: SemVer,
)

fun DocumentRecord.summary(): DocumentSummary = DocumentSummary(
    documentId = documentId,
    title = title,
    documentType = documentType,
    format = format,
    language = language,
    status = status,
    validationStatus = validationStatus,
    currentVersion = currentVersion,
)
