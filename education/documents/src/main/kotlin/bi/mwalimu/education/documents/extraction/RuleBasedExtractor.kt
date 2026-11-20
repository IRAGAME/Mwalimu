package bi.mwalimu.education.documents.extraction

import bi.mwalimu.education.core.model.ReferenceId
import bi.mwalimu.education.core.model.SourceContentLink
import bi.mwalimu.education.core.model.SourceContentType
import bi.mwalimu.education.core.model.SourceReference
import bi.mwalimu.education.core.model.SourceRelationship
import bi.mwalimu.education.core.model.SourceTransformation
import bi.mwalimu.education.core.model.SourceTransformationMethod
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.documents.model.ExtractedBlock
import bi.mwalimu.education.documents.model.ExtractedBlockKind
import bi.mwalimu.education.documents.model.ExtractionMethod
import bi.mwalimu.education.documents.model.ProposalContext
import bi.mwalimu.education.documents.model.ProposalNode
import bi.mwalimu.education.documents.model.ProposalNodeKind
import bi.mwalimu.education.documents.model.ProposalWarning
import bi.mwalimu.education.documents.util.Ids
import java.text.Normalizer

/**
 * Deterministic structural extractor. It copies text from the source into an
 * editable proposal and classifies it from headings and explicit labels. It
 * does not paraphrase, translate, invent Kirundi, or assign a pedagogical
 * confidence score.
 */
class RuleBasedExtractor : PedagogicalExtractor {
    override val method = ExtractionMethod.RULE_BASED

    private data class Label(val kind: ProposalNodeKind, val title: String, val value: String)

    override fun extract(request: ExtractionRequest): ExtractionDraft {
        val nodes = mutableListOf<NodeBuilder>()
        val references = mutableListOf<SourceReference>()
        val warnings = mutableListOf<ProposalWarning>()
        var nextNode = 1
        var nextReference = 1
        var chapter: NodeBuilder? = null
        var section: NodeBuilder? = null
        var container: NodeBuilder? = null
        var truncated = false

        fun newNode(kind: ProposalNodeKind, title: String, confidence: Double?): NodeBuilder {
            val node = NodeBuilder(
                id = "NODE-" + nextNode.toString().padStart(4, '0'),
                kind = kind,
                title = title.take(300).ifBlank { "Sans titre" },
                confidence = confidence,
            )
            nextNode += 1
            return node
        }

        fun addRoot(node: NodeBuilder) {
            node.order = nodes.size + 1
            nodes += node
        }

        fun addChild(parent: NodeBuilder, node: NodeBuilder) {
            node.order = parent.children.size + 1
            parent.children += node
        }

        fun parentOf(): NodeBuilder? = container ?: section ?: chapter

        fun createReference(block: ExtractedBlock): SourceReference {
            val reference = SourceReference(
                referenceId = ReferenceId("REF-" + Ids.reference().removePrefix("REF-") + "-" + nextReference.toString().padStart(3, '0')),
                documentId = request.document.documentId,
                documentVersion = request.documentVersion,
                pageStart = block.page,
                pageEnd = block.page,
                chapter = chapter?.title,
                section = section?.title,
                sourceExcerpt = block.text?.take(4000),
                relationship = SourceRelationship.DIRECT_EXTRACTION,
                transformation = SourceTransformation(
                    method = SourceTransformationMethod.RULE_BASED,
                    description = "Extraction structurelle déterministe",
                    tool = "mwalimu-rule-extractor",
                    toolVersion = "1.0.0",
                ),
                validationStatus = SourceValidationStatus.PENDING,
                confidence = block.confidence,
                contentLinks = listOf(
                    SourceContentLink(
                        contentType = SourceContentType.EXTRACTION_PROPOSAL,
                        contentId = request.proposalId.value,
                    ),
                ),
                createdAt = request.createdAt,
            )
            nextReference += 1
            references += reference
            return reference
        }

        fun appendText(node: NodeBuilder, text: String) {
            val current = node.text
            val updated = if (current.isNullOrBlank()) text else current + "\n" + text
            if (updated.length > 8000) {
                node.text = updated.take(8000)
                truncated = true
            } else {
                node.text = updated
            }
        }

        fun attach(block: ExtractedBlock, node: NodeBuilder) {
            node.references += createReference(block)
            node.confidence = minConfidence(node.confidence, block.confidence)
            if (block.confidence != null && block.confidence < 0.6) {
                warnings += ProposalWarning(
                    code = "LOW_OCR_CONFIDENCE",
                    message = "Texte OCR de confiance faible (${"%.2f".format(block.confidence)}).",
                    nodeId = node.id,
                    sourceReferenceId = node.references.last().referenceId,
                )
            }
            if (block.text != null) appendText(node, block.text)
        }

        for (block in request.extracted.blocks) {
            if (block.kind == ExtractedBlockKind.PAGE_BREAK) continue
            val text = block.text?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            when (block.kind) {
                ExtractedBlockKind.CHAPTER -> {
                    if (text.isNotBlank()) {
                        val node = newNode(ProposalNodeKind.CHAPTER, text, block.confidence)
                        attach(block, node)
                        addRoot(node)
                        chapter = node
                        section = null
                        container = node
                    }
                }
                ExtractedBlockKind.SECTION -> {
                    if (text.isNotBlank()) {
                        val label = label(text)
                        val kind = label?.kind ?: ProposalNodeKind.SECTION
                        val title = label?.title ?: text
                        val node = newNode(kind, title, block.confidence)
                        attach(block, node)
                        val parent = chapter
                        if (parent == null) addRoot(node) else addChild(parent, node)
                        if (kind == ProposalNodeKind.SECTION) {
                            section = node
                        }
                        container = node
                    }
                }
                ExtractedBlockKind.TITLE -> {
                    if (text.isNotBlank()) {
                        val node = newNode(ProposalNodeKind.LESSON, text, block.confidence)
                        attach(block, node)
                        addRoot(node)
                        container = node
                    }
                }
                ExtractedBlockKind.HEADING -> {
                    if (text.isNotBlank()) {
                        val label = label(text, allowValue = true)
                        val kind = label?.kind ?: ProposalNodeKind.SECTION
                        val title = label?.title ?: text
                        val node = newNode(kind, title, block.confidence)
                        attach(block, node)
                        label?.value?.takeIf { it.isNotBlank() }?.let { node.text = it }
                        val parent = section ?: chapter
                        if (parent == null) addRoot(node) else addChild(parent, node)
                        if (kind == ProposalNodeKind.SECTION) section = node
                        container = node
                    }
                }
                ExtractedBlockKind.PARAGRAPH,
                ExtractedBlockKind.LIST_ITEM,
                -> {
                    if (text.isNotBlank()) {
                        val label = label(text)
                        if (label != null) {
                            val node = newNode(label.kind, label.title, block.confidence)
                            attach(block, node)
                            node.text = label.value.takeIf { it.isNotBlank() }
                            val parent = parentOf()
                            if (parent == null) addRoot(node) else addChild(parent, node)
                            container = node
                        } else {
                            val target = container ?: run {
                                val root = newNode(ProposalNodeKind.LESSON, request.document.title, null)
                                addRoot(root)
                                container = root
                                root
                            }
                            attach(block, target)
                        }
                    }
                }
                ExtractedBlockKind.TABLE -> {
                    val node = newNode(ProposalNodeKind.RESOURCE, "Tableau", block.confidence)
                    attach(block, node)
                    val parent = parentOf()
                    if (parent == null) addRoot(node) else addChild(parent, node)
                }
                ExtractedBlockKind.FIGURE,
                ExtractedBlockKind.IMAGE,
                -> {
                    val node = newNode(ProposalNodeKind.RESOURCE, block.imageRef ?: "Figure", block.confidence)
                    node.references += createReference(block)
                    val parent = parentOf()
                    if (parent == null) addRoot(node) else addChild(parent, node)
                }
                ExtractedBlockKind.PAGE_BREAK -> Unit
            }
        }

        if (nodes.isEmpty()) {
            warnings += ProposalWarning(
                code = "NO_STRUCTURED_TEXT",
                message = "Aucun contenu structuré n'a pu être proposé.",
            )
        }
        request.extracted.warnings.forEach { warning ->
            warnings += ProposalWarning(code = warning.code, message = warning.message)
        }
        val missingContext = buildList {
            if (request.document.country == null) add("country")
            if (request.document.educationLevel == null) add("education_level")
            if (request.document.grade == null) add("grade")
            if (request.document.subject == null) add("subject")
        }
        if (missingContext.isNotEmpty()) {
            warnings += ProposalWarning(
                code = "CONTEXT_INCOMPLETE",
                message = "Contexte non renseigné : ${missingContext.joinToString(", ")}. Aucune valeur n'est inventée.",
            )
        }
        if (truncated) {
            warnings += ProposalWarning(
                code = "PROPOSAL_TEXT_TRUNCATED",
                message = "Un texte de proposition dépassait 8000 caractères et a été tronqué.",
            )
        }

        val confidences = request.extracted.blocks.mapNotNull { it.confidence }
        return ExtractionDraft(
            method = method,
            context = ProposalContext(
                country = request.document.country,
                educationLevel = request.document.educationLevel,
                grade = request.document.grade,
                subject = request.document.subject,
                language = request.document.language,
            ),
            nodes = nodes.map { it.freeze() },
            references = references,
            confidence = if (confidences.isEmpty()) null else confidences.average(),
            warnings = warnings,
        )
    }

    private fun label(text: String, allowValue: Boolean = true): Label? {
        val normalized = normalize(text)
        val keys = listOf(
            "objectif" to (ProposalNodeKind.OBJECTIVE to "Objectif"),
            "competence" to (ProposalNodeKind.COMPETENCY to "Compétence"),
            "prerequis" to (ProposalNodeKind.PREREQUISITE to "Prérequis"),
            "activite" to (ProposalNodeKind.ACTIVITY to "Activité"),
            "exercice" to (ProposalNodeKind.EXERCISE to "Exercice"),
            "evaluation" to (ProposalNodeKind.ASSESSMENT to "Évaluation"),
            "exemple" to (ProposalNodeKind.EXAMPLE to "Exemple"),
            "ressource" to (ProposalNodeKind.RESOURCE to "Ressource"),
            "materiel" to (ProposalNodeKind.RESOURCE to "Matériel"),
        )
        for ((key, target) in keys) {
            val only = Regex("^$key(s|es)?\\s*:?\\s*$")
            if (only.matches(normalized)) return Label(target.first, target.second, "")
            if (allowValue) {
                val withValue = Regex("^$key(s|es)?\\s*[:\\-–]\\s*(.*)$")
                withValue.matchEntire(normalized)?.let { match ->
                    val originalValue = text.substringAfter(':').substringAfter('–').substringAfter('-').trim()
                    val value = if (originalValue.isNotBlank()) originalValue else match.groupValues[2].trim()
                    return Label(target.first, target.second, value)
                }
            }
        }
        return null
    }

    private fun normalize(text: String): String {
        val decomposed = Normalizer.normalize(text.lowercase().trim(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{M}+"), "").replace(Regex("\\s+"), " ")
    }

    private fun minConfidence(current: Double?, candidate: Double?): Double? = when {
        candidate == null -> current
        current == null -> candidate
        else -> minOf(current, candidate)
    }

    private class NodeBuilder(
        val id: String,
        val kind: ProposalNodeKind,
        val title: String,
        var text: String? = null,
        var confidence: Double?,
        var order: Int = 1,
        val references: MutableList<SourceReference> = mutableListOf(),
        val children: MutableList<NodeBuilder> = mutableListOf(),
    ) {
        fun freeze(): ProposalNode = ProposalNode(
            nodeId = id,
            kind = kind,
            title = title,
            text = text?.trim()?.ifBlank { null },
            order = order,
            sourceReferenceIds = references.map { it.referenceId },
            confidence = confidence,
            children = children.map { it.freeze() },
        )
    }
}
