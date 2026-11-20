package bi.mwalimu.education.documents

import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.ProposalId
import bi.mwalimu.education.core.model.ReferenceId
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.SourceReference
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.core.model.ValidationRecord
import bi.mwalimu.education.core.model.ValidationRecordId
import bi.mwalimu.education.core.model.ValidationRecordStatus
import bi.mwalimu.education.core.model.ValidationSubjectType
import bi.mwalimu.education.documents.extraction.PedagogicalExtractor
import bi.mwalimu.education.documents.extraction.ProposalWorkspace
import bi.mwalimu.education.documents.extraction.RuleBasedExtractor
import bi.mwalimu.education.documents.ingestion.DocumentImporter
import bi.mwalimu.education.documents.ingestion.DocumentImportResult
import bi.mwalimu.education.documents.ingestion.ImportDocumentRequest
import bi.mwalimu.education.documents.ingestion.ImportVersionRequest
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.DocumentStatus
import bi.mwalimu.education.documents.model.ExtractedDocument
import bi.mwalimu.education.documents.model.ExtractionProposal
import bi.mwalimu.education.documents.model.ProcessingJob
import bi.mwalimu.education.documents.model.ProcessingType
import bi.mwalimu.education.documents.model.ProposalStatus
import bi.mwalimu.education.documents.ocr.OcrEngine
import bi.mwalimu.education.documents.parser.ParserRegistry
import bi.mwalimu.education.documents.processing.ProcessingService
import bi.mwalimu.education.documents.provenance.CreateSourceReferenceRequest
import bi.mwalimu.education.documents.provenance.ProvenanceService
import bi.mwalimu.education.documents.search.DocumentSearch
import bi.mwalimu.education.documents.search.DocumentSearchFilters
import bi.mwalimu.education.documents.search.DocumentSearchHit
import bi.mwalimu.education.documents.storage.DocumentStore
import bi.mwalimu.education.documents.storage.FilesystemDocumentStore
import bi.mwalimu.education.documents.util.AtomicFiles
import bi.mwalimu.education.documents.util.SystemTimeline
import bi.mwalimu.education.documents.util.Timeline
import bi.mwalimu.education.documents.validation.DocumentCoverageReport
import bi.mwalimu.education.documents.validation.ReportService
import bi.mwalimu.education.documents.validation.ValidationReviewRequest
import bi.mwalimu.education.documents.validation.ValidationWorkflowService
import java.nio.file.Files
import java.nio.file.Path

/**
 * Public facade for the pure-JVM documents module. It has no Android, network,
 * AI, or orchestrator dependency. OCR and AI extraction are optional adapters.
 */
class DocumentCore(
    val store: DocumentStore,
    val timeline: Timeline,
    extractor: PedagogicalExtractor = RuleBasedExtractor(),
    ocrEngine: OcrEngine? = null,
    parsers: ParserRegistry = ParserRegistry(),
) {
    private val importer = DocumentImporter(store, timeline)
    private val validation = ValidationWorkflowService(store, timeline)
    private val workspace = ProposalWorkspace(store, timeline)
    private val provenance = ProvenanceService(store, validation, timeline)
    private val processor = ProcessingService(store, timeline, parsers, extractor, workspace, ocrEngine)
    private val searchService = DocumentSearch(store)
    private val reports = ReportService(store)

    fun import(request: ImportDocumentRequest): DocumentImportResult = importer.import(request)

    fun importVersion(request: ImportVersionRequest): DocumentImportResult = importer.importVersion(request)

    fun archive(documentId: DocumentId): DocumentRecord = importer.archive(documentId)

    fun documents(includeArchived: Boolean = false): List<DocumentRecord> =
        store.listDocuments().filter { includeArchived || it.status != DocumentStatus.ARCHIVED }

    fun document(documentId: DocumentId): DocumentRecord? = store.document(documentId)

    fun original(documentId: DocumentId, version: SemVer): ByteArray? = store.original(documentId, version)

    fun process(
        documentId: DocumentId,
        version: SemVer? = null,
        type: ProcessingType = ProcessingType.FULL,
    ): ProcessingJob {
        val document = store.document(documentId)
            ?: throw DocumentCoreException("DOCUMENT_NOT_FOUND", "Document introuvable : ${documentId.value}")
        return processor.process(documentId, version ?: document.currentVersion, type)
    }

    fun extracted(documentId: DocumentId, version: SemVer? = null): ExtractedDocument? {
        val document = store.document(documentId) ?: return null
        return store.extracted(documentId, version ?: document.currentVersion)
    }

    fun jobs(): List<ProcessingJob> = store.jobs()

    fun jobsFor(documentId: DocumentId): List<ProcessingJob> = store.jobs().filter { it.documentId == documentId }

    fun proposals(): List<ExtractionProposal> = workspace.proposals()

    fun proposalsFor(documentId: DocumentId): List<ExtractionProposal> = workspace.proposalsFor(documentId)

    fun proposal(proposalId: ProposalId): ExtractionProposal? = workspace.proposal(proposalId)

    fun updateProposal(proposal: ExtractionProposal): ExtractionProposal = workspace.update(proposal)

    fun approveProposal(proposalId: ProposalId, reviewer: String, notes: String? = null): ExtractionProposal =
        workspace.approve(proposalId, reviewer, notes)

    fun rejectProposal(proposalId: ProposalId, reviewer: String, reason: String): ExtractionProposal =
        workspace.reject(proposalId, reviewer, reason)

    fun sourceReferences(): List<SourceReference> = provenance.all()

    fun sourceReference(referenceId: ReferenceId): SourceReference? = provenance.reference(referenceId)

    fun sourceReferencesForDocument(documentId: DocumentId): List<SourceReference> =
        provenance.forDocument(documentId)

    fun createSourceReference(request: CreateSourceReferenceRequest): SourceReference = provenance.create(request)

    fun validateSourceReference(referenceId: ReferenceId, verified: Boolean, reviewer: String, comment: String): SourceReference =
        provenance.validate(referenceId, verified, reviewer, comment)

    fun publicationAllowed(references: Collection<SourceReference>): Boolean = provenance.publicationAllowed(references)

    fun validationRecords(): List<ValidationRecord> = store.validationRecords()

    fun review(request: ValidationReviewRequest): ValidationRecord {
        val record = validation.review(request)
        syncDocumentValidationStatus(record)
        return record
    }

    fun revoke(recordId: ValidationRecordId, reviewer: String, comment: String): ValidationRecord {
        val record = validation.revoke(recordId, reviewer, comment)
        syncDocumentValidationStatus(record)
        return record
    }

    private fun syncDocumentValidationStatus(record: ValidationRecord) {
        if (record.subjectType != ValidationSubjectType.DOCUMENT) return
        if (validationRecords().any { it.supersedesRecordId == record.recordId }) return
        val documentId = runCatching { DocumentId(record.subjectId) }.getOrNull() ?: return
        val document = store.document(documentId) ?: return
        if (document.currentVersion != record.subjectVersion) return
        val status = when (record.overallStatus) {
            ValidationRecordStatus.APPROVED -> SourceValidationStatus.VERIFIED
            ValidationRecordStatus.REJECTED, ValidationRecordStatus.REVOKED -> SourceValidationStatus.REJECTED
            ValidationRecordStatus.PENDING -> SourceValidationStatus.PENDING
        }
        if (document.validationStatus != status) {
            store.saveDocument(
                document.copy(
                    validationStatus = status,
                    updatedAt = timeline.now(),
                ),
            )
        }
    }

    fun search(query: String, filters: DocumentSearchFilters = DocumentSearchFilters()): List<DocumentSearchHit> =
        searchService.search(query, filters)

    fun report(): DocumentCoverageReport = reports.build()

    fun backup(target: Path): Path = store.backup(target)

    companion object {
        fun open(root: Path, extractor: PedagogicalExtractor = RuleBasedExtractor(), ocrEngine: OcrEngine? = null): DocumentCore =
            DocumentCore(FilesystemDocumentStore(root), SystemTimeline(), extractor, ocrEngine)

        /**
         * Restores a backup into a new directory. Restoring never merges into an
         * existing repository, which would silently mix provenance and versions.
         */
        fun restore(
            backup: Path,
            destination: Path,
            extractor: PedagogicalExtractor = RuleBasedExtractor(),
            ocrEngine: OcrEngine? = null,
        ): DocumentCore {
            val source = backup.toAbsolutePath().normalize()
            val target = destination.toAbsolutePath().normalize()
            require(Files.isDirectory(source)) { "Sauvegarde introuvable : $source" }
            require(!Files.exists(target)) { "La destination de restauration existe déjà : $target" }
            AtomicFiles.copyTree(source, target)
            return DocumentCore(FilesystemDocumentStore(target), SystemTimeline(), extractor, ocrEngine)
        }
    }
}

class DocumentCoreException(val code: String, message: String) : RuntimeException(message)
