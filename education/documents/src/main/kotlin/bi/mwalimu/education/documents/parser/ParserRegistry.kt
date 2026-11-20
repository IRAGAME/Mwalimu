package bi.mwalimu.education.documents.parser

import bi.mwalimu.education.documents.model.DocumentFormat

class ParserRegistry(parsers: List<DocumentParser> = defaultParsers()) {
    private val byFormat: Map<DocumentFormat, DocumentParser> = parsers.associateBy { it.format }

    fun parserFor(format: DocumentFormat): DocumentParser =
        byFormat[format] ?: throw DocumentParseException("Aucun parser pour le format ${format.name}.")

    companion object {
        fun defaultParsers(): List<DocumentParser> = listOf(
            BasicPdfParser(),
            DocxDocumentParser(),
            PptxDocumentParser(),
            TextDocumentParser(),
            ImageDocumentParser(DocumentFormat.JPG),
            ImageDocumentParser(DocumentFormat.PNG),
        )
    }
}
