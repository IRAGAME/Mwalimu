package bi.mwalimu.education.documents.storage

import bi.mwalimu.education.core.model.DocumentId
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
import java.nio.file.Path

class DocumentStoreException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

interface DocumentStore {
    val root: Path

    fun listDocuments(): List<DocumentRecord>
    fun document(documentId: DocumentId): DocumentRecord?
    fun createDocument(record: DocumentRecord, original: ByteArray): DocumentRecord
    fun addDocumentVersion(record: DocumentRecord, original: ByteArray): DocumentRecord
    fun saveDocument(record: DocumentRecord)
    fun original(documentId: DocumentId, version: SemVer): ByteArray?

    fun saveExtracted(extracted: ExtractedDocument)
    fun extracted(documentId: DocumentId, version: SemVer): ExtractedDocument?

    fun saveJob(job: ProcessingJob)
    fun job(jobId: JobId): ProcessingJob?
    fun jobs(): List<ProcessingJob>

    fun saveProposal(proposal: ExtractionProposal)
    fun proposal(proposalId: ProposalId): ExtractionProposal?
    fun proposals(): List<ExtractionProposal>

    fun saveSourceReference(reference: SourceReference)
    fun sourceReference(referenceId: ReferenceId): SourceReference?
    fun sourceReferences(): List<SourceReference>

    fun saveValidationRecord(record: ValidationRecord)
    fun validationRecord(recordId: String): ValidationRecord?
    fun validationRecords(): List<ValidationRecord>

    fun backup(target: Path): Path
}
