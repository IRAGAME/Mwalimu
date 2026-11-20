package bi.mwalimu.education.documents.model

import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.IdentifierRules
import bi.mwalimu.education.core.model.LanguageTag
import bi.mwalimu.education.core.model.ProposalId
import bi.mwalimu.education.core.model.ReferenceId
import bi.mwalimu.education.core.model.SemVer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ProposalStatus {
    PENDING,
    APPROVED,
    REJECTED,
}

@Serializable
enum class ExtractionMethod {
    RULE_BASED,
    DOCUMENT_STRUCTURE,
    AI_ASSISTED,
    HUMAN_ASSISTED,
}

@Serializable
enum class ProposalNodeKind {
    CHAPTER,
    SECTION,
    LESSON,
    OBJECTIVE,
    COMPETENCY,
    PREREQUISITE,
    ACTIVITY,
    EXAMPLE,
    EXERCISE,
    ASSESSMENT,
    RESOURCE,
}

@Serializable
data class ProposalContext(
    val country: String? = null,
    @SerialName("education_level") val educationLevel: String? = null,
    val grade: String? = null,
    val subject: String? = null,
    val language: LanguageTag,
)

@Serializable
data class ProposalWarning(
    val code: String,
    val message: String,
    @SerialName("node_id") val nodeId: String? = null,
    @SerialName("source_reference_id") val sourceReferenceId: ReferenceId? = null,
)

@Serializable
data class ProposalNode(
    @SerialName("node_id") val nodeId: String,
    val kind: ProposalNodeKind,
    val title: String,
    val text: String? = null,
    val order: Int,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId>,
    val confidence: Double? = null,
    val children: List<ProposalNode>,
) {
    init {
        require(IdentifierRules.PROPOSAL_NODE.matches(nodeId)) { "node_id invalide : $nodeId" }
        require(order >= 1) { "order doit être >= 1" }
        require(confidence == null || confidence in 0.0..1.0) { "confidence doit être comprise entre 0 et 1" }
    }
}

/**
 * Editable proposal kept outside the curriculum. It can be approved or
 * rejected, but approval never mutates a lesson or publishes content.
 */
@Serializable
data class ExtractionProposal(
    @SerialName("proposal_id") val proposalId: ProposalId,
    @SerialName("document_id") val documentId: DocumentId,
    @SerialName("document_version") val documentVersion: SemVer,
    val status: ProposalStatus,
    val method: ExtractionMethod,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("reviewed_by") val reviewedBy: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
    @SerialName("review_notes") val reviewNotes: String? = null,
    val context: ProposalContext,
    val nodes: List<ProposalNode>,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId>,
    val confidence: Double? = null,
    val warnings: List<ProposalWarning>,
) {
    init {
        require(confidence == null || confidence in 0.0..1.0) { "confidence doit être comprise entre 0 et 1" }
    }
}
