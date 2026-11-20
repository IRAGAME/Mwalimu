package bi.mwalimu.education.documents.ocr

data class OcrResult(
    val text: String,
    val confidence: Double?,
    val engineName: String,
    val engineVersion: String,
    val warnings: List<String> = emptyList(),
)

sealed interface OcrOutcome {
    data class Success(val result: OcrResult) : OcrOutcome
    data class Unavailable(val reason: String) : OcrOutcome
    data class Failed(val reason: String) : OcrOutcome
}

interface OcrEngine {
    val name: String
    val version: String
    fun isAvailable(): Boolean
    fun recognize(image: ByteArray, mimeType: String): OcrOutcome
}
