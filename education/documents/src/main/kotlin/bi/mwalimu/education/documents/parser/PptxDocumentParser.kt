package bi.mwalimu.education.documents.parser

import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.documents.model.DocumentFormat
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.ExtractedBlock
import bi.mwalimu.education.documents.model.ExtractedBlockKind
import bi.mwalimu.education.documents.model.ExtractedWarning

class PptxDocumentParser : DocumentParser {
    override val format = DocumentFormat.PPTX
    override val name = "basic-pptx"
    override val version = "1.0.0"

    override fun parse(document: DocumentRecord, documentVersion: SemVer, bytes: ByteArray): ParsedDocument {
        val entries = ZipEntries.read(bytes)
        val slides = entries.keys
            .filter { Regex("^ppt/slides/slide[0-9]+\\.xml$").matches(it) }
            .sortedBy { Regex("[0-9]+").find(it)?.value?.toIntOrNull() ?: Int.MAX_VALUE }
        if (slides.isEmpty()) throw DocumentParseException("PPTX invalide : aucune diapositive trouvée.")

        val blocks = mutableListOf<ExtractedBlock>()
        val warnings = mutableListOf<ExtractedWarning>()
        val needsOcr = mutableListOf<Int>()
        var order = 0

        slides.forEachIndexed { index, entry ->
            val page = index + 1
            val xml = Xml.parse(entries.getValue(entry))
            val slide = xml.documentElement
            var textBlocks = 0
            var hasImage = false
            for (shape in Xml.descendants(slide, "sp")) {
                if (Xml.descendants(shape, "tbl").isNotEmpty()) continue
                val placeholder = Xml.firstDescendant(shape, "ph")?.let { Xml.attr(it, "type") }.orEmpty()
                val title = placeholder.equals("title", true) || placeholder.equals("ctrTitle", true)
                val paragraphs = Xml.descendants(shape, "p")
                var first = true
                for (paragraph in paragraphs) {
                    val text = Xml.descendants(paragraph, "t")
                        .mapNotNull { it.textContent }
                        .joinToString("")
                        .replace('\u00A0', ' ')
                        .trim()
                    if (text.isBlank()) continue
                    val kind = if (title && first) ExtractedBlockKind.TITLE else ExtractedBlockKind.PARAGRAPH
                    blocks += ExtractedBlock(
                        blockId = TextHeuristics.blockId(order),
                        kind = kind,
                        text = text,
                        page = page,
                        sourceOrder = order,
                    )
                    order += 1
                    textBlocks += 1
                    first = false
                }
            }
            for (table in Xml.descendants(slide, "tbl")) {
                val rows = Xml.children(table, "tr").map { row ->
                    Xml.children(row, "tc").map { cell ->
                        Xml.descendants(cell, "t")
                            .mapNotNull { it.textContent }
                            .joinToString("")
                            .trim()
                    }
                }.filter { it.isNotEmpty() }
                if (rows.isNotEmpty()) {
                    blocks += ExtractedBlock(
                        blockId = TextHeuristics.blockId(order),
                        kind = ExtractedBlockKind.TABLE,
                        text = rows.joinToString("\n") { it.joinToString(" | ") },
                        page = page,
                        tableRows = rows,
                        sourceOrder = order,
                    )
                    order += 1
                    textBlocks += 1
                }
            }
            if (Xml.descendants(slide, "blip").isNotEmpty() || Xml.descendants(slide, "pic").isNotEmpty()) {
                hasImage = true
            }
            if (textBlocks == 0) {
                if (hasImage) {
                    needsOcr += page
                    warnings += ExtractedWarning(
                        "PPTX_SLIDE_NEEDS_OCR",
                        "Diapositive $page sans texte mais avec image : OCR ou rendu requis.",
                        page,
                    )
                } else {
                    warnings += ExtractedWarning(
                        "PPTX_SLIDE_NO_TEXT",
                        "Diapositive $page sans texte.",
                        page,
                    )
                }
            }
        }

        val media = entries.keys.filter { it.startsWith("ppt/media/") }.sorted()
        media.forEach { name ->
            blocks += ExtractedBlock(
                blockId = TextHeuristics.blockId(order),
                kind = ExtractedBlockKind.FIGURE,
                page = null,
                imageRef = name,
                sourceOrder = order,
            )
            order += 1
        }
        if (media.isNotEmpty()) {
            warnings += ExtractedWarning(
                "PPTX_MEDIA_NOT_ANCHORED",
                "Les médias PPTX sont conservés, mais leur ancrage précis à une diapositive n'est pas extrait.",
            )
        }
        if (blocks.none { !it.text.isNullOrBlank() }) {
            warnings += ExtractedWarning("EMPTY_TEXT", "Aucun texte exploitable dans le PPTX.")
        }
        return ParsedDocument(
            pageCount = slides.size,
            blocks = blocks,
            warnings = warnings,
            needsOcrPages = needsOcr.distinct().sorted(),
        )
    }
}
