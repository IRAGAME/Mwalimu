package bi.mwalimu.education.documents.search

import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.SourceValidationStatus
import bi.mwalimu.education.documents.model.DocumentFormat
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.DocumentStatus
import bi.mwalimu.education.documents.model.DocumentType
import bi.mwalimu.education.documents.model.ProposalNode
import bi.mwalimu.education.documents.model.ProposalStatus
import bi.mwalimu.education.documents.storage.DocumentStore
import java.text.Normalizer

enum class DocumentSearchKind {
    DOCUMENT,
    EXTRACTED_TEXT,
    PROPOSAL,
    SOURCE_REFERENCE,
}

data class DocumentSearchFilters(
    val country: String? = null,
    val educationLevel: String? = null,
    val grade: String? = null,
    val subject: String? = null,
    val language: String? = null,
    val documentType: DocumentType? = null,
    val format: DocumentFormat? = null,
    val validationStatus: SourceValidationStatus? = null,
    val includeArchived: Boolean = false,
    val documentId: DocumentId? = null,
    val proposalStatus: ProposalStatus? = null,
    val kinds: Set<DocumentSearchKind> = emptySet(),
)

data class DocumentSearchHit(
    val kind: DocumentSearchKind,
    val id: String,
    val documentId: DocumentId,
    val documentVersion: String,
    val title: String,
    val excerpt: String,
    val score: Double,
)

/**
 * Offline lexical search across document metadata, extracted text, editable
 * proposals, and provenance. No index daemon or network service is involved.
 */
class DocumentSearch(private val store: DocumentStore) {
    fun search(query: String, filters: DocumentSearchFilters = DocumentSearchFilters()): List<DocumentSearchHit> {
        val tokens = tokens(query)
        if (tokens.isEmpty()) return emptyList()
        val hits = mutableListOf<DocumentSearchHit>()
        val documents = store.listDocuments().filter { matches(it, filters) }
        for (document in documents) {
            val version = document.currentVersion
            val extracted = store.extracted(document.documentId, version)
            val metadata = metadataText(document)
            val body = extracted?.text.orEmpty()

            val documentScore = score(tokens, document.title, "$metadata\n$body")
            if (documentScore > 0 && selected(DocumentSearchKind.DOCUMENT, filters)) {
                hits += DocumentSearchHit(
                    DocumentSearchKind.DOCUMENT,
                    document.documentId.value,
                    document.documentId,
                    version.value,
                    document.title,
                    excerpt("$metadata\n$body", tokens),
                    documentScore,
                )
            }
            val bodyScore = score(tokens, document.title, body)
            if (body.isNotBlank() && bodyScore > 0 && selected(DocumentSearchKind.EXTRACTED_TEXT, filters)) {
                hits += DocumentSearchHit(
                    DocumentSearchKind.EXTRACTED_TEXT,
                    "${document.documentId.value}@${version.value}",
                    document.documentId,
                    version.value,
                    "${document.title} — texte extrait",
                    excerpt(body, tokens),
                    bodyScore,
                )
            }
            for (proposal in store.proposals().filter { it.documentId == document.documentId }) {
                if (filters.proposalStatus != null && proposal.status != filters.proposalStatus) continue
                val text = proposal.nodes.flatMap { it.texts() }.joinToString("\n")
                val proposalScore = score(tokens, proposal.nodes.firstOrNull()?.title.orEmpty(), text)
                if (proposalScore > 0 && selected(DocumentSearchKind.PROPOSAL, filters)) {
                    hits += DocumentSearchHit(
                        DocumentSearchKind.PROPOSAL,
                        proposal.proposalId.value,
                        document.documentId,
                        version.value,
                        proposal.nodes.firstOrNull()?.title ?: proposal.proposalId.value,
                        excerpt(text, tokens),
                        proposalScore,
                    )
                }
            }
            for (reference in store.sourceReferences().filter { it.documentId == document.documentId }) {
                val text = listOfNotNull(
                    reference.referenceId.value,
                    reference.chapter,
                    reference.section,
                    reference.sourceExcerpt,
                    reference.notes,
                ).joinToString("\n")
                val referenceScore = score(tokens, reference.referenceId.value, text)
                if (referenceScore > 0 && selected(DocumentSearchKind.SOURCE_REFERENCE, filters)) {
                    hits += DocumentSearchHit(
                        DocumentSearchKind.SOURCE_REFERENCE,
                        reference.referenceId.value,
                        document.documentId,
                        reference.documentVersion.value,
                        "Source ${reference.referenceId.value}",
                        excerpt(text, tokens),
                        referenceScore,
                    )
                }
            }
        }
        return hits.sortedWith(compareByDescending<DocumentSearchHit> { it.score }.thenBy { it.title })
    }

    private fun matches(document: DocumentRecord, filters: DocumentSearchFilters): Boolean {
        if (!filters.includeArchived && document.status == DocumentStatus.ARCHIVED) return false
        if (filters.documentId != null && document.documentId != filters.documentId) return false
        if (filters.country != null && document.country != filters.country) return false
        if (filters.educationLevel != null && document.educationLevel != filters.educationLevel) return false
        if (filters.grade != null && document.grade != filters.grade) return false
        if (filters.subject != null && document.subject != filters.subject) return false
        if (filters.language != null && document.language.value != filters.language) return false
        if (filters.documentType != null && document.documentType != filters.documentType) return false
        if (filters.format != null && document.format != filters.format) return false
        if (filters.validationStatus != null && document.validationStatus != filters.validationStatus) return false
        return true
    }

    private fun selected(kind: DocumentSearchKind, filters: DocumentSearchFilters): Boolean =
        filters.kinds.isEmpty() || kind in filters.kinds

    private fun metadataText(document: DocumentRecord): String = listOfNotNull(
        document.title,
        document.documentType.name,
        document.format.name,
        document.language.value,
        document.country,
        document.educationLevel,
        document.grade,
        document.subject,
        document.author,
        document.publisher,
        document.sourceInstitution,
        document.notes,
    ).joinToString("\n")

    private fun ProposalNode.texts(): List<String> =
        listOfNotNull(title, text) + children.flatMap { it.texts() }

    private fun score(tokens: List<String>, title: String, body: String): Double {
        val normalizedTitle = normalize(title)
        val normalizedBody = normalize(body)
        var score = 0.0
        for (token in tokens) {
            if (normalizedTitle.contains(token)) score += if (normalizedTitle == token) 20.0 else 6.0
            if (normalizedBody.contains(token)) score += 1.0 + minOf(2.0, count(normalizedBody, token) * 0.1)
        }
        return score
    }

    private fun count(text: String, token: String): Int {
        var index = text.indexOf(token)
        var count = 0
        while (index >= 0) {
            count += 1
            index = text.indexOf(token, index + token.length)
        }
        return count
    }

    private fun tokens(query: String): List<String> =
        normalize(query).split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .distinct()

    private fun normalize(value: String): String =
        Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun excerpt(text: String, tokens: List<String>, max: Int = 240): String {
        val flat = text.replace(Regex("\\s+"), " ").trim()
        if (flat.isEmpty()) return ""
        val normalized = normalize(flat)
        val index = tokens.map { normalized.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: 0
        val start = (index - 60).coerceAtLeast(0)
        val end = (start + max).coerceAtMost(flat.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < flat.length) "…" else ""
        return prefix + flat.substring(start, end) + suffix
    }
}
