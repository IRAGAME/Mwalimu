package bi.mwalimu.education.documents.parser

import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.documents.model.DocumentFormat
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.ExtractedBlock
import bi.mwalimu.education.documents.model.ExtractedBlockKind
import bi.mwalimu.education.documents.model.ExtractedWarning

class DocxDocumentParser : DocumentParser {
    override val format = DocumentFormat.DOCX
    override val name = "basic-docx"
    override val version = "1.0.0"

    override fun parse(document: DocumentRecord, documentVersion: SemVer, bytes: ByteArray): ParsedDocument {
        val entries = ZipEntries.read(bytes)
        val xmlBytes = entries["word/document.xml"]
            ?: throw DocumentParseException("DOCX invalide : word/document.xml absent.")
        val xml = Xml.parse(xmlBytes)
        val body = xml.getElementsByTagNameNS("*", "body").item(0) as? org.w3c.dom.Element
            ?: xml.documentElement
        val blocks = mutableListOf<ExtractedBlock>()
        val warnings = mutableListOf<ExtractedWarning>()
        var order = 0

        for (child in Xml.children(body)) {
            when (child.localName) {
                "p" -> {
                    val text = paragraphText(child)
                    if (text.isNotBlank()) {
                        val (kind, level) = paragraphKind(child)
                        blocks += ExtractedBlock(
                            blockId = TextHeuristics.blockId(order),
                            kind = kind,
                            level = level,
                            text = text,
                            page = null,
                            sourceOrder = order,
                        )
                        order += 1
                    }
                }
                "tbl" -> {
                    val rows = tableRows(child)
                    if (rows.isNotEmpty()) {
                        blocks += ExtractedBlock(
                            blockId = TextHeuristics.blockId(order),
                            kind = ExtractedBlockKind.TABLE,
                            text = rows.joinToString("\n") { it.joinToString(" | ") },
                            page = null,
                            tableRows = rows,
                            sourceOrder = order,
                        )
                        order += 1
                    }
                }
            }
        }

        val media = entries.keys.filter { it.startsWith("word/media/") }.sorted()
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
        if (media.isNotEmpty() && blocks.none { it.kind == ExtractedBlockKind.PARAGRAPH }) {
            warnings += ExtractedWarning(
                "DOCX_IMAGE_ONLY",
                "DOCX sans texte : un rendu de page est nécessaire avant OCR.",
            )
        }
        if (blocks.none { !it.text.isNullOrBlank() }) {
            warnings += ExtractedWarning("EMPTY_TEXT", "Aucun texte exploitable dans le DOCX.")
        }
        return ParsedDocument(
            pageCount = null,
            blocks = blocks,
            warnings = warnings,
            needsOcrPages = emptyList(),
        )
    }

    private fun paragraphText(paragraph: org.w3c.dom.Element): String {
        val texts = Xml.descendants(paragraph, "t").mapNotNull { it.textContent }.filter { it.isNotEmpty() }
        return texts.joinToString("").replace('\u00A0', ' ').trim()
    }

    private fun tableRows(table: org.w3c.dom.Element): List<List<String>> =
        Xml.children(table, "tr").map { row ->
            Xml.children(row, "tc").map { cell ->
                Xml.children(cell, "p").joinToString(" ") { paragraphText(it) }.trim()
            }
        }.filter { it.isNotEmpty() }

    private fun paragraphKind(paragraph: org.w3c.dom.Element): Pair<ExtractedBlockKind, Int?> {
        val style = Xml.firstDescendant(paragraph, "pStyle")?.let { Xml.attr(it, "val") }.orEmpty()
        return when {
            style.equals("Title", ignoreCase = true) -> ExtractedBlockKind.TITLE to 1
            style.startsWith("Heading1", ignoreCase = true) -> ExtractedBlockKind.CHAPTER to 1
            style.startsWith("Heading2", ignoreCase = true) -> ExtractedBlockKind.SECTION to 2
            style.startsWith("Heading3", ignoreCase = true) ||
                style.startsWith("Heading", ignoreCase = true) -> ExtractedBlockKind.HEADING to 3
            else -> ExtractedBlockKind.PARAGRAPH to null
        }
    }
}
