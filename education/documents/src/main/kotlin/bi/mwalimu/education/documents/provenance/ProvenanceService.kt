package bi.mwalimu.education.documents.provenance

import bi.mwalimu.education.core.model.ContentRights
import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.ReferenceId
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.SourceContentLink
import bi.mwalimu.education.core.model.SourceContentType
import bi.mwalimu.education.core.model.SourceReference
import bi.mwalimu.education.core.model.SourceRelationship
import bi.mwalimu.education.core.model.SourceTransformation
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.core.model.ValidationDimensionName
import bi.mwalimu.education.core.model.ValidationState
import bi.mwalimu.education.core.model.ValidationSubjectType
import bi.mwalimu.education.documents.model.DocumentStatus
import bi.mwalimu.education.documents.storage.DocumentStore
import bi.mwalimu.education.documents.util.Ids
import bi.mwalimu.education.documents.util.Timeline
import bi.mwalimu.education.documents.validation.ValidationDimensionInput
import bi.mwalimu.education.documents.validation.ValidationReviewRequest
import bi.mwalimu.education.documents.validation.ValidationWorkflowService

data class CreateSourceReferenceRequest(
    val documentId: DocumentId,
    val documentVersion: SemVer,
    val relationship: SourceRelationship,
    val pageStart: Int? = null,
    val pageEnd: Int? = null,
    val chapter: String? = null,
    val section: String? = null,
    val paragraph: String? = null,
    val table: String? = null,
    val figure: String? = null,
    val sourceExcerpt: String? = null,
    val transformation: SourceTransformation? = null,
    val confidence: Double? = null,
    val notes: String? = null,
    val contentLinks: List<SourceContentLink> = emptyList(),
)

class ProvenanceService(
    private val store: DocumentStore,
    private val validation: ValidationWorkflowService,
    private val timeline: Timeline,
) {
    fun create(request: CreateSourceReferenceRequest): SourceReference {
        val document = store.document(request.documentId)
            ?: throw ProvenanceException("Document source introuvable : ${request.documentId.value}")
        if (document.versions.none { it.version == request.documentVersion }) {
            throw ProvenanceException("Version source introuvable : ${request.documentVersion.value}")
        }
        if (request.pageStart != null && request.pageStart < 1) {
            throw ProvenanceException("page_start doit être >= 1.")
        }
        if (request.pageStart != null && request.pageEnd != null && request.pageEnd < request.pageStart) {
            throw ProvenanceException("page_end doit être >= page_start.")
        }
        if (request.confidence != null && request.confidence !in 0.0..1.0) {
            throw ProvenanceException("La confiance doit être comprise entre 0 et 1.")
        }
        val links = request.contentLinks
        if (links.map { it.contentType to it.contentId }.size != links.map { it.contentType to it.contentId }.toSet().size) {
            throw ProvenanceException("Liens de contenu dupliqués.")
        }
        val now = timeline.now()
        val reference = SourceReference(
            referenceId = ReferenceId(Ids.reference()),
            documentId = request.documentId,
            documentVersion = request.documentVersion,
            pageStart = request.pageStart,
            pageEnd = request.pageEnd,
            chapter = request.chapter,
            section = request.section,
            paragraph = request.paragraph,
            table = request.table,
            figure = request.figure,
            sourceExcerpt = request.sourceExcerpt?.take(4000),
            relationship = request.relationship,
            transformation = request.transformation,
            validationStatus = SourceValidationStatus.PENDING,
            validatedBy = null,
            validatedAt = null,
            confidence = request.confidence,
            notes = request.notes,
            contentLinks = links,
            createdAt = now,
        )
        store.saveSourceReference(reference)
        return reference
    }

    fun validate(
        referenceId: ReferenceId,
        verified: Boolean,
        reviewer: String,
        comment: String,
    ): SourceReference {
        if (reviewer.isBlank()) throw ProvenanceException("Un réviseur est obligatoire.")
        if (!verified && comment.isBlank()) {
            throw ProvenanceException("Un rejet de provenance exige un commentaire.")
        }
        val existing = store.sourceReference(referenceId)
            ?: throw ProvenanceException("Référence de provenance introuvable : ${referenceId.value}")
        val document = store.document(existing.documentId)
            ?: throw ProvenanceException("Document source introuvable : ${existing.documentId.value}")
        if (document.status == DocumentStatus.ARCHIVED && verified) {
            throw ProvenanceException("Un document archivé ne peut pas être validé comme source active.")
        }
        if (!document.rights.processingAllowed) {
            throw ProvenanceException("Les droits de traitement du document sont refusés.")
        }
        val now = timeline.now()
        val updated = existing.copy(
            validationStatus = if (verified) SourceValidationStatus.VERIFIED else SourceValidationStatus.REJECTED,
            validatedBy = reviewer,
            validatedAt = now,
            notes = if (comment.isBlank()) existing.notes else listOfNotNull(existing.notes, comment).joinToString("\n"),
        )
        store.saveSourceReference(updated)
        validation.review(
            ValidationReviewRequest(
                subjectType = ValidationSubjectType.SOURCE_REFERENCE,
                subjectId = updated.referenceId.value,
                subjectVersion = updated.documentVersion,
                dimensions = listOf(
                    ValidationDimensionInput(
                        dimension = ValidationDimensionName.SOURCE_TRACEABILITY,
                        status = if (verified) ValidationState.PASS else ValidationState.FAIL,
                        reviewer = reviewer,
                        comment = comment.ifBlank { null },
                    ),
                ),
                reviewerIdentity = reviewer,
                comments = listOfNotNull(comment.ifBlank { null }),
                supersedesRecordId = validation.latestFor(
                    ValidationSubjectType.SOURCE_REFERENCE,
                    updated.referenceId.value,
                )?.recordId,
            ),
        )
        return updated
    }

    fun reference(referenceId: ReferenceId): SourceReference? = store.sourceReference(referenceId)

    fun forContent(contentType: SourceContentType, contentId: String): List<SourceReference> =
        store.sourceReferences().filter { reference ->
            reference.contentLinks.any { it.contentType == contentType && it.contentId == contentId }
        }

    fun forDocument(documentId: DocumentId): List<SourceReference> =
        store.sourceReferences().filter { it.documentId == documentId }

    fun all(): List<SourceReference> = store.sourceReferences()

    fun publicationAllowed(references: Collection<SourceReference>): Boolean =
        references.all { it.validationStatus == SourceValidationStatus.VERIFIED }

    fun rightsAllowRedistribution(rights: ContentRights): Boolean = rights.redistributionAllowed
}

class ProvenanceException(message: String) : RuntimeException(message)
