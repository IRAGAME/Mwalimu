package bi.mwalimu.education.documents.ingestion

import bi.mwalimu.education.core.model.ContentRights
import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.IdentifierRules
import bi.mwalimu.education.core.model.LanguageTag
import bi.mwalimu.education.core.model.SchemaVersion
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.Sha256
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.documents.model.DocumentFormat
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.DocumentStatus
import bi.mwalimu.education.documents.model.DocumentType
import bi.mwalimu.education.documents.model.DocumentVersionRecord
import bi.mwalimu.education.documents.storage.DocumentStore
import bi.mwalimu.education.documents.util.FileNames
import bi.mwalimu.education.documents.util.Hashing
import bi.mwalimu.education.documents.util.Ids
import bi.mwalimu.education.documents.util.Timeline
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

class DocumentImportException(val code: String, message: String) : RuntimeException(message)

data class ImportDocumentRequest(
    val bytes: ByteArray,
    val originalFilename: String,
    val title: String,
    val documentType: DocumentType,
    val language: LanguageTag,
    val rights: ContentRights,
    val country: String? = null,
    val educationLevel: String? = null,
    val grade: String? = null,
    val subject: String? = null,
    val author: String? = null,
    val publisher: String? = null,
    val sourceInstitution: String? = null,
    val importedBy: String? = null,
    val origin: String? = null,
    val notes: String? = null,
    val version: SemVer = SemVer("1.0.0"),
    val documentId: DocumentId? = null,
)

data class ImportVersionRequest(
    val documentId: DocumentId,
    val bytes: ByteArray,
    val originalFilename: String,
    val version: SemVer,
    val notes: String? = null,
)

sealed interface DocumentImportResult {
    data class Imported(val document: DocumentRecord) : DocumentImportResult
    data class Duplicate(
        val existingDocumentId: DocumentId,
        val existingVersion: SemVer,
        val sha256: String,
    ) : DocumentImportResult
}

class DocumentImporter(
    private val store: DocumentStore,
    private val timeline: Timeline,
    private val maxBytes: Long = 100L * 1024L * 1024L,
) {
    fun import(request: ImportDocumentRequest): DocumentImportResult {
        validateCommon(request.title, request.language, request.country, request.grade, request.subject)
        if (!request.rights.processingAllowed) {
            throw DocumentImportException(
                "RIGHTS_PROCESSING_DENIED",
                "Le document n'autorise pas le traitement ; l'import est refusé.",
            )
        }
        val format = detectFormat(request.bytes, request.originalFilename)
        validateBytes(request.bytes, request.originalFilename, format)
        val checksum = Hashing.sha256(request.bytes)
        findDuplicate(checksum)?.let { duplicate ->
            return DocumentImportResult.Duplicate(
                existingDocumentId = duplicate.first,
                existingVersion = duplicate.second,
                sha256 = checksum,
            )
        }

        val id = request.documentId ?: DocumentId(Ids.document())
        if (store.document(id) != null) {
            throw DocumentImportException("DOCUMENT_ID_EXISTS", "L'identifiant ${id.value} existe déjà.")
        }
        val now = timeline.now()
        val diskName = FileNames.diskSafe(request.originalFilename)
        val relativePath = "documents/${id.value}/versions/${request.version.value}/original/$diskName"
        val version = DocumentVersionRecord(
            version = request.version,
            importedAt = now,
            originalFilename = request.originalFilename,
            relativePath = relativePath,
            mimeType = mimeOf(format),
            sizeBytes = request.bytes.size.toLong(),
            sha256 = Sha256(checksum),
            notes = request.notes,
        )
        val record = DocumentRecord(
            schemaVersion = SchemaVersion("1.0"),
            documentId = id,
            title = request.title.trim(),
            documentType = request.documentType,
            format = format,
            language = request.language,
            country = request.country,
            educationLevel = request.educationLevel,
            grade = request.grade,
            subject = request.subject,
            author = request.author,
            publisher = request.publisher,
            sourceInstitution = request.sourceInstitution,
            rights = request.rights,
            currentVersion = request.version,
            versions = listOf(version),
            status = DocumentStatus.ACTIVE,
            validationStatus = SourceValidationStatus.PENDING,
            importedAt = now,
            importedBy = request.importedBy,
            origin = request.origin,
            archivedAt = null,
            notes = request.notes,
            createdAt = now,
            updatedAt = now,
        )
        return DocumentImportResult.Imported(store.createDocument(record, request.bytes))
    }

    fun importVersion(request: ImportVersionRequest): DocumentImportResult {
        val existing = store.document(request.documentId)
            ?: throw DocumentImportException("DOCUMENT_NOT_FOUND", "Document introuvable : ${request.documentId.value}")
        if (existing.status == DocumentStatus.ARCHIVED) {
            throw DocumentImportException("DOCUMENT_ARCHIVED", "Un document archivé ne reçoit pas de nouvelle version.")
        }
        if (!existing.rights.processingAllowed) {
            throw DocumentImportException("RIGHTS_PROCESSING_DENIED", "Le document n'autorise pas le traitement.")
        }
        if (existing.versions.any { it.version == request.version }) {
            throw DocumentImportException("VERSION_EXISTS", "La version ${request.version.value} existe déjà.")
        }
        val format = detectFormat(request.bytes, request.originalFilename)
        if (format != existing.format) {
            throw DocumentImportException(
                "FORMAT_CHANGED",
                "La nouvelle version doit conserver le format ${existing.format.name}.",
            )
        }
        validateBytes(request.bytes, request.originalFilename, format)
        val checksum = Hashing.sha256(request.bytes)
        findDuplicate(checksum)?.let { duplicate ->
            return DocumentImportResult.Duplicate(
                existingDocumentId = duplicate.first,
                existingVersion = duplicate.second,
                sha256 = checksum,
            )
        }
        val now = timeline.now()
        val diskName = FileNames.diskSafe(request.originalFilename)
        val relativePath = "documents/${existing.documentId.value}/versions/${request.version.value}/original/$diskName"
        val version = DocumentVersionRecord(
            version = request.version,
            importedAt = now,
            originalFilename = request.originalFilename,
            relativePath = relativePath,
            mimeType = mimeOf(format),
            sizeBytes = request.bytes.size.toLong(),
            sha256 = Sha256(checksum),
            notes = request.notes,
        )
        val updated = existing.copy(
            currentVersion = request.version,
            versions = existing.versions + version,
            updatedAt = now,
        )
        return DocumentImportResult.Imported(store.addDocumentVersion(updated, request.bytes))
    }

    fun archive(documentId: DocumentId): DocumentRecord {
        val record = store.document(documentId)
            ?: throw DocumentImportException("DOCUMENT_NOT_FOUND", "Document introuvable : ${documentId.value}")
        if (record.status == DocumentStatus.ARCHIVED) return record
        val now = timeline.now()
        val archived = record.copy(status = DocumentStatus.ARCHIVED, archivedAt = now, updatedAt = now)
        store.saveDocument(archived)
        return archived
    }

    private fun findDuplicate(checksum: String): Pair<DocumentId, SemVer>? {
        for (document in store.listDocuments()) {
            document.versions.firstOrNull { it.sha256.value == checksum }?.let { version ->
                return document.documentId to version.version
            }
        }
        return null
    }

    private fun validateCommon(
        title: String,
        language: LanguageTag,
        country: String?,
        grade: String?,
        subject: String?,
    ) {
        if (title.trim().length < 2 || title.length > 300) {
            throw DocumentImportException("TITLE_INVALID", "Le titre doit contenir entre 2 et 300 caractères.")
        }
        if (language.value.isBlank()) {
            throw DocumentImportException("LANGUAGE_INVALID", "La langue du document est obligatoire.")
        }
        if (country != null && !IdentifierRules.COUNTRY.matches(country)) {
            throw DocumentImportException("COUNTRY_INVALID", "Code pays invalide : $country")
        }
        if (grade != null && !IdentifierRules.GRADE.matches(grade)) {
            throw DocumentImportException("GRADE_INVALID", "Niveau invalide : $grade")
        }
        if (subject != null && !IdentifierRules.SUBJECT.matches(subject)) {
            throw DocumentImportException("SUBJECT_INVALID", "Matière invalide : $subject")
        }
    }

    private fun validateBytes(bytes: ByteArray, filename: String, format: DocumentFormat) {
        if (bytes.isEmpty()) throw DocumentImportException("EMPTY_FILE", "Le fichier est vide.")
        if (bytes.size.toLong() > maxBytes) {
            throw DocumentImportException("FILE_TOO_LARGE", "Le fichier dépasse la limite de $maxBytes octets.")
        }
        val magicOk = when (format) {
            DocumentFormat.PDF -> bytes.startsWith("%PDF-".toByteArray())
            DocumentFormat.DOCX -> bytes.startsWith(byteArrayOf(0x50, 0x4B, 0x03, 0x04)) && zipContains(bytes, "word/document.xml")
            DocumentFormat.PPTX -> bytes.startsWith(byteArrayOf(0x50, 0x4B, 0x03, 0x04)) && zipContains(bytes, "ppt/presentation.xml")
            DocumentFormat.JPG -> bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
            DocumentFormat.PNG -> bytes.size >= 8 && bytes.take(8).toByteArray().contentEquals(
                byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A),
            )
            DocumentFormat.TXT -> isUtf8Text(bytes)
        }
        if (!magicOk) {
            throw DocumentImportException(
                "FORMAT_MISMATCH",
                "Le contenu de $filename ne correspond pas au format ${format.name}.",
            )
        }
    }

    private fun detectFormat(bytes: ByteArray, filename: String): DocumentFormat {
        val extension = filename.substringAfterLast('.', "").lowercase()
        val declared = when (extension) {
            "pdf" -> DocumentFormat.PDF
            "docx" -> DocumentFormat.DOCX
            "pptx" -> DocumentFormat.PPTX
            "txt" -> DocumentFormat.TXT
            "jpg", "jpeg" -> DocumentFormat.JPG
            "png" -> DocumentFormat.PNG
            else -> throw DocumentImportException(
                "UNSUPPORTED_FORMAT",
                "Extension non prise en charge : ${extension.ifBlank { "(aucune)" }}",
            )
        }
        val detected = when {
            bytes.startsWith("%PDF-".toByteArray()) -> DocumentFormat.PDF
            bytes.startsWith(byteArrayOf(0x50, 0x4B, 0x03, 0x04)) ->
                when {
                    zipContains(bytes, "word/document.xml") -> DocumentFormat.DOCX
                    zipContains(bytes, "ppt/presentation.xml") -> DocumentFormat.PPTX
                    else -> null
                }
            bytes.startsWith(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())) -> DocumentFormat.JPG
            bytes.startsWith(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)) -> DocumentFormat.PNG
            else -> null
        }
        if (detected != null && detected != declared) {
            throw DocumentImportException(
                "FORMAT_MISMATCH",
                "L'extension indique ${declared.name} mais le contenu est ${detected.name}.",
            )
        }
        return declared
    }

    private fun zipContains(bytes: ByteArray, entry: String): Boolean {
        return try {
            ZipInputStream(bytes.inputStream()).use { zip ->
                var current = zip.nextEntry
                while (current != null) {
                    if (current.name == entry) return true
                    current = zip.nextEntry
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun isUtf8Text(bytes: ByteArray): Boolean {
        if (bytes.any { it == 0.toByte() }) return false
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes))
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun mimeOf(format: DocumentFormat): String = when (format) {
        DocumentFormat.PDF -> "application/pdf"
        DocumentFormat.DOCX -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        DocumentFormat.PPTX -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        DocumentFormat.TXT -> "text/plain"
        DocumentFormat.JPG -> "image/jpeg"
        DocumentFormat.PNG -> "image/png"
    }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }
}
