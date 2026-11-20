package bi.mwalimu.education.documents.model

import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.SemVer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ExtractedBlockKind {
    TITLE,
    CHAPTER,
    SECTION,
    HEADING,
    PARAGRAPH,
    TABLE,
    FIGURE,
    IMAGE,
    LIST_ITEM,
    PAGE_BREAK,
}

@Serializable
data class ParserInfo(
    val name: String,
    val version: String,
)

@Serializable
data class OcrEngineInfo(
    val name: String,
    val version: String,
)

@Serializable
data class ExtractedWarning(
    val code: String,
    val message: String,
    val page: Int? = null,
)

@Serializable
data class ExtractedBlock(
    @SerialName("block_id") val blockId: String,
    val kind: ExtractedBlockKind,
    val level: Int? = null,
    val text: String? = null,
    val page: Int? = null,
    @SerialName("table_rows") val tableRows: List<List<String>>? = null,
    @SerialName("image_ref") val imageRef: String? = null,
    @SerialName("source_order") val sourceOrder: Int,
    val confidence: Double? = null,
)

/**
 * Structured text obtained from a source version. Page numbers are present only
 * when the format or OCR adapter can establish them; they are never fabricated
 * for formats such as DOCX that do not store pagination.
 */
@Serializable
data class ExtractedDocument(
    @SerialName("schema_version") val schemaVersion: String = "1.0",
    @SerialName("document_id") val documentId: DocumentId,
    @SerialName("document_version") val documentVersion: SemVer,
    val format: DocumentFormat,
    val parser: ParserInfo,
    @SerialName("extracted_at") val extractedAt: String,
    @SerialName("page_count") val pageCount: Int? = null,
    val text: String,
    val blocks: List<ExtractedBlock>,
    val warnings: List<ExtractedWarning>,
    @SerialName("needs_ocr_pages") val needsOcrPages: List<Int>,
    @SerialName("ocr_engines") val ocrEngines: List<OcrEngineInfo> = emptyList(),
)
