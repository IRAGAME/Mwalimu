package bi.mwalimu.education.documents.storage

import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.IdentifierRules
import bi.mwalimu.education.core.model.JobId
import bi.mwalimu.education.core.model.ProposalId
import bi.mwalimu.education.core.model.ReferenceId
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.SourceReference
import bi.mwalimu.education.core.model.ValidationRecord
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.ExtractedDocument
import bi.mwalimu.education.documents.model.ExtractionProposal
import bi.mwalimu.education.documents.model.ProcessingJob
import bi.mwalimu.education.documents.util.AtomicFiles
import bi.mwalimu.education.documents.util.Ids
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.serialization.SerializationException

class FilesystemDocumentStore(override val root: Path) : DocumentStore {
    private val absoluteRoot = root.toAbsolutePath().normalize()
    private val documentsDir = absoluteRoot.resolve("documents")
    private val jobsDir = absoluteRoot.resolve("jobs")
    private val proposalsDir = absoluteRoot.resolve("proposals")
    private val referencesDir = absoluteRoot.resolve("references")
    private val validationDir = absoluteRoot.resolve("validation")
    private val stagingDir = absoluteRoot.resolve(".staging")

    init {
        listOf(documentsDir, jobsDir, proposalsDir, referencesDir, validationDir, stagingDir)
            .forEach { Files.createDirectories(it) }
    }

    override fun listDocuments(): List<DocumentRecord> =
        listJson(documentsDir, "document.json").map(::decodeDocument).sortedBy { it.documentId.value }

    override fun document(documentId: DocumentId): DocumentRecord? {
        val path = documentPath(documentId).resolve("document.json")
        if (!Files.isRegularFile(path)) return null
        return decodeDocument(path)
    }

    override fun createDocument(record: DocumentRecord, original: ByteArray): DocumentRecord {
        val finalDir = documentPath(record.documentId)
        if (Files.exists(finalDir)) {
            throw DocumentStoreException("Un document existe déjà avec l'identifiant ${record.documentId.value}")
        }
        val staging = stagingDir.resolve(Ids.job())
        Files.createDirectories(staging)
        try {
            val version = record.versions.last()
            val prefix = "documents/${record.documentId.value}/"
            require(version.relativePath.startsWith(prefix)) { "Chemin original incohérent" }
            writeOriginal(staging, version.relativePath.removePrefix(prefix), original)
            writeDocument(staging.resolve("document.json"), record)
            Files.createDirectories(finalDir.parent)
            AtomicFiles.move(staging, finalDir)
        } catch (error: Throwable) {
            AtomicFiles.deleteTree(staging)
            throw error
        }
        return record
    }

    override fun addDocumentVersion(record: DocumentRecord, original: ByteArray): DocumentRecord {
        val version = record.versions.last()
        val versionDir = documentPath(record.documentId).resolve("versions/${version.version.value}")
        if (Files.exists(versionDir)) {
            throw DocumentStoreException("La version ${version.version.value} existe déjà pour ${record.documentId.value}")
        }
        val staging = stagingDir.resolve(Ids.job())
        Files.createDirectories(staging)
        try {
            val prefix = "documents/${record.documentId.value}/versions/${version.version.value}/"
            require(version.relativePath.startsWith(prefix)) { "Chemin original incohérent" }
            writeOriginal(staging, version.relativePath.removePrefix(prefix), original)
            Files.createDirectories(versionDir.parent)
            AtomicFiles.move(staging, versionDir)
            writeDocument(documentPath(record.documentId).resolve("document.json"), record)
        } catch (error: Throwable) {
            AtomicFiles.deleteTree(staging)
            AtomicFiles.deleteTree(versionDir)
            throw error
        }
        return record
    }

    override fun saveDocument(record: DocumentRecord) {
        writeDocument(documentPath(record.documentId).resolve("document.json"), record)
    }

    override fun original(documentId: DocumentId, version: SemVer): ByteArray? {
        val record = document(documentId) ?: return null
        val versionRecord = record.versions.firstOrNull { it.version == version } ?: return null
        val target = safeResolve(versionRecord.relativePath) ?: return null
        if (!Files.isRegularFile(target)) return null
        return Files.readAllBytes(target)
    }

    override fun saveExtracted(extracted: ExtractedDocument) {
        val path = documentPath(extracted.documentId)
            .resolve("versions/${extracted.documentVersion.value}/extracted.json")
        writeJson(path, ExtractedDocument.serializer(), extracted)
    }

    override fun extracted(documentId: DocumentId, version: SemVer): ExtractedDocument? {
        val path = documentPath(documentId).resolve("versions/${version.value}/extracted.json")
        if (!Files.isRegularFile(path)) return null
        return readJson(path, ExtractedDocument.serializer())
    }

    override fun saveJob(job: ProcessingJob) {
        writeJson(jobsDir.resolve("${job.jobId.value}.json"), ProcessingJob.serializer(), job)
    }

    override fun job(jobId: JobId): ProcessingJob? {
        val path = jobsDir.resolve("${jobId.value}.json")
        return if (Files.isRegularFile(path)) readJson(path, ProcessingJob.serializer()) else null
    }

    override fun jobs(): List<ProcessingJob> =
        listJson(jobsDir, null).map { readJson(it, ProcessingJob.serializer()) }.sortedBy { it.createdAt }

    override fun saveProposal(proposal: ExtractionProposal) {
        writeJson(proposalsDir.resolve("${proposal.proposalId.value}.json"), ExtractionProposal.serializer(), proposal)
    }

    override fun proposal(proposalId: ProposalId): ExtractionProposal? {
        val path = proposalsDir.resolve("${proposalId.value}.json")
        return if (Files.isRegularFile(path)) readJson(path, ExtractionProposal.serializer()) else null
    }

    override fun proposals(): List<ExtractionProposal> =
        listJson(proposalsDir, null).map { readJson(it, ExtractionProposal.serializer()) }.sortedBy { it.createdAt }

    override fun saveSourceReference(reference: SourceReference) {
        writeJson(
            referencesDir.resolve("${reference.referenceId.value}.json"),
            SourceReference.serializer(),
            reference,
        )
    }

    override fun sourceReference(referenceId: ReferenceId): SourceReference? {
        val path = referencesDir.resolve("${referenceId.value}.json")
        return if (Files.isRegularFile(path)) readJson(path, SourceReference.serializer()) else null
    }

    override fun sourceReferences(): List<SourceReference> =
        listJson(referencesDir, null)
            .map { readJson(it, SourceReference.serializer()) }
            .sortedBy { it.referenceId.value }

    override fun saveValidationRecord(record: ValidationRecord) {
        writeJson(
            validationDir.resolve("${record.recordId.value}.json"),
            ValidationRecord.serializer(),
            record,
        )
    }

    override fun validationRecord(recordId: String): ValidationRecord? {
        if (!IdentifierRules.VALIDATION_RECORD.matches(recordId)) return null
        val path = validationDir.resolve("$recordId.json")
        return if (Files.isRegularFile(path)) readJson(path, ValidationRecord.serializer()) else null
    }

    override fun validationRecords(): List<ValidationRecord> =
        listJson(validationDir, null)
            .map { readJson(it, ValidationRecord.serializer()) }
            .sortedBy { it.createdAt }

    override fun backup(target: Path): Path {
        val destination = target.toAbsolutePath().normalize()
        require(!destination.startsWith(absoluteRoot)) { "La sauvegarde ne peut pas être créée dans le dépôt" }
        require(!Files.exists(destination)) { "La destination de sauvegarde existe déjà : $destination" }
        Files.createDirectories(destination)
        listOf(documentsDir, jobsDir, proposalsDir, referencesDir, validationDir)
            .filter { Files.exists(it) }
            .forEach { source ->
                AtomicFiles.copyTree(source, destination.resolve(source.fileName.toString()))
            }
        return destination
    }

    private fun documentPath(documentId: DocumentId): Path {
        val target = documentsDir.resolve(documentId.value).normalize()
        require(target.startsWith(documentsDir)) { "Identifiant documentaire hors du dépôt" }
        return target
    }

    private fun safeResolve(relativePath: String): Path? {
        if (!bi.mwalimu.education.core.repository.PathSafety.isSafeRelative(relativePath)) return null
        val target = absoluteRoot.resolve(relativePath).normalize()
        return if (target.startsWith(absoluteRoot)) target else null
    }

    private fun writeOriginal(base: Path, localRelativePath: String, bytes: ByteArray) {
        if (!bi.mwalimu.education.core.repository.PathSafety.isSafeRelative(localRelativePath)) {
            throw DocumentStoreException("Chemin original invalide : $localRelativePath")
        }
        val originalTarget = base.resolve(localRelativePath).normalize()
        if (!originalTarget.startsWith(base)) {
            throw DocumentStoreException("Chemin original hors du document : $localRelativePath")
        }
        AtomicFiles.writeBytes(originalTarget, bytes)
    }

    private fun <T> writeJson(path: Path, serializer: kotlinx.serialization.KSerializer<T>, value: T) {
        AtomicFiles.writeJson(path, serializer, value, DocumentJson.instance)
    }

    private fun <T> readJson(path: Path, serializer: kotlinx.serialization.KSerializer<T>): T {
        try {
            return DocumentJson.instance.decodeFromString(serializer, Files.readString(path))
        } catch (error: SerializationException) {
            throw DocumentStoreException("JSON documentaire invalide : $path (${error.message})", error)
        } catch (error: IllegalArgumentException) {
            throw DocumentStoreException("Données documentaires invalides : $path (${error.message})", error)
        }
    }

    private fun decodeDocument(path: Path): DocumentRecord = readJson(path, DocumentRecord.serializer())

    private fun writeDocument(path: Path, record: DocumentRecord) {
        writeJson(path, DocumentRecord.serializer(), record)
    }

    private fun listJson(directory: Path, fixedName: String?): List<Path> {
        if (!Files.isDirectory(directory)) return emptyList()
        Files.walk(directory).use { stream ->
            return stream
                .filter { Files.isRegularFile(it) }
                .filter { path ->
                    val name = path.fileName.toString()
                    if (fixedName != null) name == fixedName else name.endsWith(".json")
                }
                .filter { path ->
                    fixedName != null || path.parent == directory
                }
                .sorted()
                .toList()
        }
    }
}
