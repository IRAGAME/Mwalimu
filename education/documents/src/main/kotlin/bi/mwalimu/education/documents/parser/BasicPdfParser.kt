package bi.mwalimu.education.documents.parser

import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.documents.model.DocumentFormat
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.ExtractedBlock
import bi.mwalimu.education.documents.model.ExtractedWarning
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/**
 * Conservative PDF text extractor.
 *
 * It understands simple text content streams, uncompressed or FlateDecode.
 * Encrypted PDFs, exotic filters, CID font cmaps and inline images are reported
 * as warnings. Scanned pages are marked for OCR; rendering a PDF page is left to
 * an explicitly configured adapter rather than hidden in this parser.
 */
class BasicPdfParser : DocumentParser {
    override val format = DocumentFormat.PDF
    override val name = "basic-pdf"
    override val version = "1.0.0"

    private data class PdfObject(val id: Int, val body: String)

    override fun parse(document: DocumentRecord, documentVersion: SemVer, bytes: ByteArray): ParsedDocument {
        val raw = bytes.toString(StandardCharsets.ISO_8859_1)
        if (!raw.startsWith("%PDF-")) throw DocumentParseException("Signature PDF absente.")
        val warnings = mutableListOf<ExtractedWarning>()
        if (raw.contains("/Encrypt")) {
            warnings += ExtractedWarning(
                "PDF_ENCRYPTED",
                "PDF chiffré : aucun déchiffrement n'est tenté sans adaptateur explicite.",
            )
            return ParsedDocument(null, emptyList(), warnings, emptyList())
        }
        val objects = Regex("(?s)(\\d+)\\s+\\d+\\s+obj(.*?)endobj")
            .findAll(raw)
            .map { match -> PdfObject(match.groupValues[1].toInt(), match.groupValues[2]) }
            .associateBy { it.id }
        if (objects.isEmpty()) {
            warnings += ExtractedWarning("PDF_NO_OBJECTS", "Aucun objet PDF lisible n'a été trouvé.")
            return ParsedDocument(null, emptyList(), warnings, emptyList())
        }

        val pages = orderedPages(objects)
        if (pages.isEmpty()) {
            warnings += ExtractedWarning("PDF_NO_PAGES", "Aucune page PDF lisible n'a été trouvée.")
            return ParsedDocument(null, emptyList(), warnings, emptyList())
        }
        if (pages.size > 1 && !hasPageTree(objects)) {
            warnings += ExtractedWarning(
                "PDF_PAGE_ORDER_INEXACT",
                "Ordre des pages déduit des numéros d'objets, faute d'arbre /Pages exploitable.",
            )
        }

        val blocks = mutableListOf<ExtractedBlock>()
        val needsOcr = mutableListOf<Int>()
        var order = 0
        pages.forEachIndexed { index, page ->
            val pageNumber = index + 1
            val pageBody = page.body.substringBefore("stream")
            val contentRefs = contentReferences(pageBody)
            val pageLines = mutableListOf<String>()
            for (ref in contentRefs) {
                val contentObject = objects[ref] ?: continue
                val stream = decodeStream(contentObject.body, warnings, pageNumber) ?: continue
                pageLines += PdfTextExtractor.extract(stream)
            }
            val pageBlocks = TextHeuristics.blocksFromLines(pageLines, pageNumber, order)
            blocks += pageBlocks
            order += pageBlocks.size
            if (pageBlocks.isEmpty()) {
                if (pageBody.contains("/XObject") || pageBody.contains("/Image")) {
                    needsOcr += pageNumber
                    warnings += ExtractedWarning(
                        "PDF_PAGE_NEEDS_OCR",
                        "Page $pageNumber sans texte mais avec image : OCR ou rendu requis.",
                        pageNumber,
                    )
                } else {
                    warnings += ExtractedWarning(
                        "PDF_PAGE_NO_TEXT",
                        "Page $pageNumber sans texte extractible.",
                        pageNumber,
                    )
                }
            }
        }
        if (blocks.none { !it.text.isNullOrBlank() } && needsOcr.isEmpty()) {
            warnings += ExtractedWarning(
                "PDF_NO_TEXT",
                "Aucun texte n'a pu être extrait ; le PDF peut utiliser une police non prise en charge.",
            )
        }
        return ParsedDocument(
            pageCount = pages.size,
            blocks = blocks,
            warnings = warnings,
            needsOcrPages = needsOcr.distinct().sorted(),
        )
    }

    private fun orderedPages(objects: Map<Int, PdfObject>): List<PdfObject> {
        val catalog = objects.values.firstOrNull { type(it.body) == "Catalog" }
        val root = catalog?.let { Regex("/Pages\\s+(\\d+)\\s+\\d+\\s+R").find(it.body)?.groupValues?.get(1)?.toIntOrNull() }
        val collected = mutableListOf<PdfObject>()
        val visited = mutableSetOf<Int>()
        if (root != null) collectPages(root, objects, visited, collected)
        if (collected.isNotEmpty()) return collected
        return objects.values.filter { type(it.body) == "Page" }.sortedBy { it.id }
    }

    private fun collectPages(
        objectId: Int,
        objects: Map<Int, PdfObject>,
        visited: MutableSet<Int>,
        collected: MutableList<PdfObject>,
    ) {
        if (!visited.add(objectId)) return
        val node = objects[objectId] ?: return
        when (type(node.body)) {
            "Page" -> collected += node
            "Pages" -> {
                val kids = Regex("(?s)/Kids\\s*\\[(.*?)]").find(node.body)?.groupValues?.get(1).orEmpty()
                Regex("(\\d+)\\s+\\d+\\s+R").findAll(kids).forEach { match ->
                    collectPages(match.groupValues[1].toInt(), objects, visited, collected)
                }
            }
        }
    }

    private fun hasPageTree(objects: Map<Int, PdfObject>): Boolean =
        objects.values.any { type(it.body) == "Pages" }

    private fun type(body: String): String? =
        Regex("/Type\\s*/([A-Za-z]+)").find(body)?.groupValues?.get(1)

    private fun contentReferences(pageBody: String): List<Int> {
        Regex("(?s)/Contents\\s*\\[(.*?)]").find(pageBody)?.let { match ->
            return Regex("(\\d+)\\s+\\d+\\s+R")
                .findAll(match.groupValues[1])
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toList()
        }
        val direct = Regex("/Contents\\s+(\\d+)\\s+\\d+\\s+R").find(pageBody) ?: return emptyList()
        return listOfNotNull(direct.groupValues[1].toIntOrNull())
    }

    private fun decodeStream(body: String, warnings: MutableList<ExtractedWarning>, page: Int): ByteArray? {
        val marker = body.indexOf("stream")
        if (marker < 0) return null
        var start = marker + "stream".length
        if (start < body.length && body[start] == '\r') start += 1
        if (start < body.length && body[start] == '\n') start += 1
        val end = body.indexOf("endstream", start)
        if (end < 0) return null
        val dictionary = body.substring(0, marker)
        var data = body.substring(start, end)
        if (data.endsWith("\r\n")) data = data.dropLast(2) else if (data.endsWith("\n")) data = data.dropLast(1)
        val raw = data.toByteArray(StandardCharsets.ISO_8859_1)
        val filter = Regex("/Filter\\s*(\\[[^]]*]|/[A-Za-z0-9]+)").find(dictionary)?.groupValues?.get(1).orEmpty()
        return when {
            filter.isBlank() -> raw
            filter.contains("FlateDecode") && !filter.contains("DecodeParms") -> inflate(raw, warnings, page)
            filter.contains("FlateDecode") -> inflate(raw, warnings, page)
            else -> {
                warnings += ExtractedWarning(
                    "PDF_FILTER_UNSUPPORTED",
                    "Page $page : filtre $filter non pris en charge.",
                    page,
                )
                null
            }
        }
    }

    private fun inflate(raw: ByteArray, warnings: MutableList<ExtractedWarning>, page: Int): ByteArray? {
        return try {
            val inflater = Inflater()
            inflater.setInput(raw)
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                output.write(buffer, 0, count)
                if (output.size() > 50 * 1024 * 1024) {
                    throw DocumentParseException("Flux PDF décompressé trop volumineux.")
                }
            }
            inflater.end()
            output.toByteArray()
        } catch (error: DataFormatException) {
            warnings += ExtractedWarning(
                "PDF_FLATE_INVALID",
                "Page $page : flux FlateDecode illisible.",
                page,
            )
            null
        } catch (error: DocumentParseException) {
            warnings += ExtractedWarning("PDF_STREAM_TOO_LARGE", error.message ?: "Flux trop volumineux.", page)
            null
        }
    }
}

private object PdfTextExtractor {
    private val whitespace = Regex("\\s+")

    fun extract(stream: ByteArray): List<String> {
        val text = collect(stream)
        return text
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lineSequence()
            .map { it.replace(whitespace, " ").trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }

    private fun collect(stream: ByteArray): String {
        val source = stream.toString(StandardCharsets.ISO_8859_1)
        val output = StringBuilder()
        var index = 0
        var inText = false
        var pending = StringBuilder()
        var arrayDepth = 0
        while (index < source.length) {
            val c = source[index]
            when {
                c == '%' -> {
                    while (index < source.length && source[index] != '\n' && source[index] != '\r') index += 1
                }
                c == '(' -> {
                    val parsed = parseLiteral(source, index)
                    if (inText) pending.append(parsed.first).append(' ')
                    index = parsed.second
                }
                c == '<' && index + 1 < source.length && source[index + 1] == '<' -> {
                    index += 2
                    var depth = 1
                    while (index < source.length && depth > 0) {
                        if (source[index] == '<' && index + 1 < source.length && source[index + 1] == '<') {
                            depth += 1
                            index += 2
                        } else if (source[index] == '>' && index + 1 < source.length && source[index + 1] == '>') {
                            depth -= 1
                            index += 2
                        } else {
                            index += 1
                        }
                    }
                }
                c == '<' -> {
                    val parsed = parseHex(source, index)
                    if (inText) pending.append(parsed.first).append(' ')
                    index = parsed.second
                }
                c == '[' -> {
                    arrayDepth += 1
                    index += 1
                }
                c == ']' -> {
                    if (arrayDepth > 0) arrayDepth -= 1
                    index += 1
                }
                c.isWhitespace() -> index += 1
                else -> {
                    val start = index
                    while (index < source.length && !source[index].isWhitespace() &&
                        source[index] !in charArrayOf('(', ')', '<', '>', '[', ']', '{', '}', '/', '%')
                    ) {
                        index += 1
                    }
                    val token = source.substring(start, index)
                    when (token) {
                        "BT" -> inText = true
                        "ET" -> {
                            flush(output, pending)
                            output.append('\n')
                            inText = false
                        }
                        "Tj", "TJ" -> flush(output, pending)
                        "'" -> {
                            output.append('\n')
                            flush(output, pending)
                        }
                        "\"" -> {
                            output.append('\n')
                            flush(output, pending)
                        }
                        "Td", "TD", "T*" -> output.append('\n')
                        "BI" -> {
                            val end = source.indexOf("EI", index)
                            index = if (end >= 0) end + 2 else source.length
                        }
                    }
                    if (index == start) index += 1
                }
            }
        }
        flush(output, pending)
        return output.toString()
    }

    private fun flush(output: StringBuilder, pending: StringBuilder) {
        if (pending.isNotEmpty()) {
            output.append(pending)
            pending.clear()
        }
    }

    private fun parseLiteral(source: String, start: Int): Pair<String, Int> {
        val bytes = ByteArrayOutputStream()
        var index = start + 1
        var depth = 1
        while (index < source.length) {
            val c = source[index]
            when {
                c == '\\' -> {
                    index += 1
                    if (index >= source.length) break
                    when (val escaped = source[index]) {
                        'n' -> bytes.write('\n'.code)
                        'r' -> bytes.write('\r'.code)
                        't' -> bytes.write('\t'.code)
                        'b' -> bytes.write('\b'.code)
                        'f' -> bytes.write(12)
                        '(', ')', '\\' -> bytes.write(escaped.code)
                        '\r' -> {
                            index += 1
                            if (index < source.length && source[index] == '\n') index += 1
                            continue
                        }
                        '\n' -> {
                            index += 1
                            continue
                        }
                        in '0'..'7' -> {
                            var value = 0
                            var count = 0
                            while (index < source.length && count < 3 && source[index] in '0'..'7') {
                                value = value * 8 + (source[index] - '0')
                                index += 1
                                count += 1
                            }
                            bytes.write(value and 0xFF)
                            continue
                        }
                        else -> bytes.write(escaped.code)
                    }
                    index += 1
                }
                c == '(' -> {
                    depth += 1
                    bytes.write(c.code)
                    index += 1
                }
                c == ')' -> {
                    depth -= 1
                    if (depth == 0) {
                        index += 1
                        break
                    }
                    bytes.write(c.code)
                    index += 1
                }
                else -> {
                    bytes.write(c.code)
                    index += 1
                }
            }
        }
        return decode(bytes.toByteArray()) to index
    }

    private fun parseHex(source: String, start: Int): Pair<String, Int> {
        val builder = StringBuilder()
        var index = start + 1
        while (index < source.length && source[index] != '>') {
            if (source[index].isWhitespace()) {
                index += 1
                continue
            }
            if (source[index].digitToIntOrNull(16) == null) break
            builder.append(source[index])
            index += 1
        }
        if (index < source.length && source[index] == '>') index += 1
        if (builder.length % 2 == 1) builder.append('0')
        val bytes = ByteArray(builder.length / 2) { position ->
            builder.substring(position * 2, position * 2 + 2).toInt(16).toByte()
        }
        return decode(bytes) to index
    }

    private fun decode(bytes: ByteArray): String {
        if (bytes.size >= 2) {
            if (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
            }
            if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
                return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
            }
        }
        return String(bytes, Charset.forName("ISO-8859-1"))
    }
}
