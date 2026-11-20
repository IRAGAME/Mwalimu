package bi.mwalimu.education.documents.extraction

import bi.mwalimu.education.core.model.ProposalId
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.SourceContentLink
import bi.mwalimu.education.core.model.SourceContentType
import bi.mwalimu.education.core.model.SourceReference
import bi.mwalimu.education.core.model.SourceRelationship
import bi.mwalimu.education.core.model.SourceTransformation
import bi.mwalimu.education.core.model.SourceTransformationMethod
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.core.model.ReferenceId
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.ExtractedBlock
import bi.mwalimu.education.documents.model.ExtractedBlockKind
import bi.mwalimu.education.documents.model.ExtractedDocument
import bi.mwalimu.education.documents.model.ExtractionMethod
import bi.mwalimu.education.documents.model.ProposalContext
import bi.mwalimu.education.documents.model.ProposalNode
import bi.mwalimu.education.documents.model.ProposalNodeKind
import bi.mwalimu.education.documents.model.ProposalWarning
import bi.mwalimu.education.documents.util.Ids

data class ExtractionRequest(
    val document: DocumentRecord,
    val documentVersion: SemVer,
    val extracted: ExtractedDocument,
    val proposalId: ProposalId,
    val createdAt: String,
)

data class ExtractionDraft(
    val method: ExtractionMethod,
    val context: ProposalContext,
    val nodes: List<ProposalNode>,
    val references: List<SourceReference>,
    val confidence: Double?,
    val warnings: List<ProposalWarning>,
)

interface PedagogicalExtractor {
    val method: ExtractionMethod
    fun extract(request: ExtractionRequest): ExtractionDraft
}

/**
 * Optional boundary for an external or local AI extractor. The core never
 * depends on an implementation and never calls a model implicitly.
 */
interface AiExtractionAdapter : PedagogicalExtractor {
    fun isAvailable(): Boolean
}
