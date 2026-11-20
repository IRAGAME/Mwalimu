package bi.mwalimu.education.documents.parser

import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.documents.model.DocumentFormat
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.ExtractedBlock
import bi.mwalimu.education.documents.model.ExtractedWarning
import bi.mwalimu.education.documents.model.OcrEngineInfo

data class ParsedDocument(
    val pageCount: Int?,
    val blocks: List<ExtractedBlock>,
    val warnings: List<ExtractedWarning>,
    val needsOcrPages: List<Int>,
    val ocrEngines: List<OcrEngineInfo> = emptyList(),
)

interface DocumentParser {
    val format: DocumentFormat
    val name: String
    val version: String

    fun parse(document: DocumentRecord, documentVersion: SemVer, bytes: ByteArray): ParsedDocument
}

class DocumentParseException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
