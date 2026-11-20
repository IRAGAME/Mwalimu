package bi.mwalimu.education.documents.validation

import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.documents.model.DocumentStatus
import bi.mwalimu.education.documents.model.ProposalStatus
import bi.mwalimu.education.documents.storage.DocumentStore

data class DocumentCoverageReport(
    val totalDocuments: Int,
    val activeDocuments: Int,
    val archivedDocuments: Int,
    val pendingValidation: Int,
    val needsOcr: Int,
    val pendingProposals: Int,
    val pendingReferences: Int,
    val verifiedReferences: Int,
    val rejectedReferences: Int,
    val jobs: Int,
)

class ReportService(private val store: DocumentStore) {
    fun build(): DocumentCoverageReport {
        val documents = store.listDocuments()
        val needsOcr = documents.count { document ->
            store.extracted(document.documentId, document.currentVersion)?.needsOcrPages?.isNotEmpty() == true
        }
        val references = store.sourceReferences()
        return DocumentCoverageReport(
            totalDocuments = documents.size,
            activeDocuments = documents.count { it.status == DocumentStatus.ACTIVE },
            archivedDocuments = documents.count { it.status == DocumentStatus.ARCHIVED },
            pendingValidation = documents.count { it.validationStatus == SourceValidationStatus.PENDING },
            needsOcr = needsOcr,
            pendingProposals = store.proposals().count { it.status == ProposalStatus.PENDING },
            pendingReferences = references.count { it.validationStatus == SourceValidationStatus.PENDING },
            verifiedReferences = references.count { it.validationStatus == SourceValidationStatus.VERIFIED },
            rejectedReferences = references.count { it.validationStatus == SourceValidationStatus.REJECTED },
            jobs = store.jobs().size,
        )
    }
}
