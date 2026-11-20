package bi.mwalimu.education.documents.parser

import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.documents.model.DocumentFormat
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.ExtractedBlock
import bi.mwalimu.education.documents.model.ExtractedBlockKind
import bi.mwalimu.education.documents.model.ExtractedWarning

class TextDocumentParser : DocumentParser {
    override val format = DocumentFormat.TXT
    override val name = "basic-text"
    override val version = "1.0.0"

    override fun parse(document: DocumentRecord, documentVersion: SemVer, bytes: ByteArray): ParsedDocument {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        val hasPagination = text.contains('\u000C')
        val pages = if (hasPagination) text.split('\u000C') else listOf(text)
        val blocks = mutableListOf<ExtractedBlock>()
        var order = 0
        pages.forEachIndexed { index, pageText ->
            val page = if (hasPagination) index + 1 else null
            if (index > 0) {
                blocks += ExtractedBlock(
                    blockId = TextHeuristics.blockId(order),
                    kind = ExtractedBlockKind.PAGE_BREAK,
                    page = page,
                    sourceOrder = order,
                )
                order += 1
            }
            val lines = pageText.replace("\r\n", "\n").replace('\r', '\n').split('\n')
            val pageBlocks = TextHeuristics.blocksFromLines(lines, page, order)
            blocks += pageBlocks
            order += pageBlocks.size
        }
        val warnings = if (blocks.none { it.kind != ExtractedBlockKind.PAGE_BREAK && !it.text.isNullOrBlank() }) {
            listOf(ExtractedWarning("EMPTY_TEXT", "Le fichier texte ne contient aucun texte exploitable."))
        } else {
            emptyList()
        }
        return ParsedDocument(
            pageCount = if (hasPagination) pages.size else null,
            blocks = blocks,
            warnings = warnings,
            needsOcrPages = emptyList(),
        )
    }
}
