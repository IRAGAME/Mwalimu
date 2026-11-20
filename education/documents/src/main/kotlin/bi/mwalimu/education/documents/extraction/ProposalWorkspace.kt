package bi.mwalimu.education.documents.extraction

import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.ProposalId
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.SourceContentType
import bi.mwalimu.education.core.model.SourceReference
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.documents.model.ExtractionProposal
import bi.mwalimu.education.documents.model.ProposalNode
import bi.mwalimu.education.documents.model.ProposalStatus
import bi.mwalimu.education.documents.storage.DocumentStore
import bi.mwalimu.education.documents.util.Ids
import bi.mwalimu.education.documents.util.Timeline

/**
 * Editable proposal workspace. Proposals are never published curriculum and
 * approval here only marks the editorial proposal as reviewed. Promotion to a
 * lesson remains a separate, explicit operation outside this module.
 */
class ProposalWorkspace(
    private val store: DocumentStore,
    private val timeline: Timeline,
) {
    fun saveDraft(
        documentId: DocumentId,
        documentVersion: SemVer,
        proposalId: ProposalId,
        draft: ExtractionDraft,
        createdAt: String,
    ): ExtractionProposal {
        if (store.proposal(proposalId) != null) {
            throw ProposalWorkspaceException("Une proposition existe déjà : ${proposalId.value}")
        }
        val referenceIds = draft.references.map { it.referenceId }
        if (referenceIds.size != referenceIds.toSet().size) {
            throw ProposalWorkspaceException("Identifiants de provenance dupliqués dans la proposition.")
        }
        val declared = draft.nodes.flatMap { it.allReferenceIds() }.toSet()
        val covered = referenceIds.toSet()
        if (!covered.containsAll(declared)) {
            throw ProposalWorkspaceException("Un nœud référence une provenance absente du brouillon.")
        }
        val proposal = ExtractionProposal(
            proposalId = proposalId,
            documentId = documentId,
            documentVersion = documentVersion,
            status = ProposalStatus.PENDING,
            method = draft.method,
            createdAt = createdAt,
            updatedAt = createdAt,
            reviewedBy = null,
            reviewedAt = null,
            reviewNotes = null,
            context = draft.context,
            nodes = draft.nodes,
            sourceReferenceIds = referenceIds,
            confidence = draft.confidence,
            warnings = draft.warnings,
        )
        validateReferences(proposal, draft.references)
        draft.references.forEach { store.saveSourceReference(it) }
        store.saveProposal(proposal)
        return proposal
    }

    fun update(proposal: ExtractionProposal): ExtractionProposal {
        val existing = store.proposal(proposal.proposalId)
            ?: throw ProposalWorkspaceException("Proposition introuvable : ${proposal.proposalId.value}")
        if (existing.status != ProposalStatus.PENDING) {
            throw ProposalWorkspaceException("Seule une proposition PENDING peut être modifiée.")
        }
        if (proposal.status != ProposalStatus.PENDING) {
            throw ProposalWorkspaceException("Une modification ne peut pas changer le statut de la proposition.")
        }
        if (proposal.documentId != existing.documentId || proposal.documentVersion != existing.documentVersion) {
            throw ProposalWorkspaceException("Le document source d'une proposition est immuable.")
        }
        val referenceIds = proposal.sourceReferenceIds
        if (referenceIds.size != referenceIds.toSet().size) {
            throw ProposalWorkspaceException("Identifiants de provenance dupliqués.")
        }
        val declared = proposal.nodes.flatMap { it.allReferenceIds() }.toSet()
        if (!referenceIds.toSet().containsAll(declared)) {
            throw ProposalWorkspaceException("Un nœud référence une provenance absente de la proposition.")
        }
        val references = referenceIds.map { id ->
            store.sourceReference(id)
                ?: throw ProposalWorkspaceException("Référence de provenance introuvable : ${id.value}")
        }
        validateReferences(proposal, references)
        val updated = proposal.copy(
            createdAt = existing.createdAt,
            updatedAt = timeline.now(),
            reviewedBy = null,
            reviewedAt = null,
            reviewNotes = null,
            method = if (proposal.method == existing.method) proposal.method else existing.method,
        )
        store.saveProposal(updated)
        return updated
    }

    fun approve(proposalId: ProposalId, reviewer: String, notes: String? = null): ExtractionProposal {
        if (reviewer.isBlank()) throw ProposalWorkspaceException("Un réviseur est obligatoire.")
        val existing = store.proposal(proposalId)
            ?: throw ProposalWorkspaceException("Proposition introuvable : ${proposalId.value}")
        if (existing.status != ProposalStatus.PENDING) {
            throw ProposalWorkspaceException("Cette proposition n'est plus en attente de revue.")
        }
        existing.sourceReferenceIds.forEach { id ->
            if (store.sourceReference(id) == null) {
                throw ProposalWorkspaceException("Provenance manquante : ${id.value}")
            }
        }
        val now = timeline.now()
        val updated = existing.copy(
            status = ProposalStatus.APPROVED,
            reviewedBy = reviewer,
            reviewedAt = now,
            reviewNotes = notes,
            updatedAt = now,
        )
        store.saveProposal(updated)
        return updated
    }

    fun reject(proposalId: ProposalId, reviewer: String, reason: String): ExtractionProposal {
        if (reviewer.isBlank()) throw ProposalWorkspaceException("Un réviseur est obligatoire.")
        if (reason.isBlank()) throw ProposalWorkspaceException("Un motif de rejet est obligatoire.")
        val existing = store.proposal(proposalId)
            ?: throw ProposalWorkspaceException("Proposition introuvable : ${proposalId.value}")
        if (existing.status != ProposalStatus.PENDING) {
            throw ProposalWorkspaceException("Cette proposition n'est plus en attente de revue.")
        }
        val now = timeline.now()
        val updated = existing.copy(
            status = ProposalStatus.REJECTED,
            reviewedBy = reviewer,
            reviewedAt = now,
            reviewNotes = reason,
            updatedAt = now,
        )
        store.saveProposal(updated)
        return updated
    }

    fun proposal(proposalId: ProposalId): ExtractionProposal? = store.proposal(proposalId)

    fun proposals(): List<ExtractionProposal> = store.proposals()

    fun proposalsFor(documentId: DocumentId): List<ExtractionProposal> =
        store.proposals().filter { it.documentId == documentId }

    fun newProposalId(): ProposalId = ProposalId(Ids.proposal())

    private fun validateReferences(proposal: ExtractionProposal, references: List<SourceReference>) {
        val proposalId = proposal.proposalId.value
        references.forEach { reference ->
            if (reference.validationStatus != SourceValidationStatus.PENDING &&
                reference.validationStatus != SourceValidationStatus.VERIFIED
            ) {
                throw ProposalWorkspaceException(
                    "Une proposition ne peut pas contenir de provenance rejetée : ${reference.referenceId.value}",
                )
            }
            if (reference.contentLinks.none {
                    it.contentType == SourceContentType.EXTRACTION_PROPOSAL && it.contentId == proposalId
                }
            ) {
                throw ProposalWorkspaceException(
                    "La provenance ${reference.referenceId.value} n'est pas liée à cette proposition.",
                )
            }
        }
    }
}

private fun ProposalNode.allReferenceIds(): List<bi.mwalimu.education.core.model.ReferenceId> =
    sourceReferenceIds + children.flatMap { it.allReferenceIds() }

class ProposalWorkspaceException(message: String) : RuntimeException(message)
