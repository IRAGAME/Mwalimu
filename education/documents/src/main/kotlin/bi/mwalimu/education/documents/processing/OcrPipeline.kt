package bi.mwalimu.education.documents.processing

import bi.mwalimu.education.core.model.DocumentId
import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.documents.model.DocumentFormat
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.ExtractedDocument
import bi.mwalimu.education.documents.model.ExtractedWarning
import bi.mwalimu.education.documents.model.OcrEngineInfo
import bi.mwalimu.education.documents.ocr.OcrEngine
import bi.mwalimu.education.documents.ocr.OcrOutcome
import bi.mwalimu.education.documents.parser.TextHeuristics

internal data class OcrApplication(
    val document: ExtractedDocument,
    val pagesRecognized: Int,
    val warnings: List<String>,
)

/**
 * OCR is optional and adapter-driven. Image bytes can be sent directly to an
 * OCR engine. Scanned PDF/PPTX pages require a rendering adapter that this
 * module deliberately does not pretend to provide.
 */
internal class OcrPipeline(private val engine: OcrEngine?) {
    fun apply(
        document: DocumentRecord,
        version: SemVer,
        extracted: ExtractedDocument,
        original: ByteArray?,
    ): OcrApplication {
        val warnings = mutableListOf<String>()
        if (extracted.needsOcrPages.isEmpty()) {
            return OcrApplication(extracted, 0, warnings)
        }
        if (document.format != DocumentFormat.JPG && document.format != DocumentFormat.PNG) {
            warnings += "OCR_RENDERING_UNAVAILABLE: le rendu des pages ${document.format.name} n'est pas configuré."
            return OcrApplication(extracted, 0, warnings)
        }
        if (original == null) {
            warnings += "OCR_SOURCE_MISSING: fichier original indisponible."
            return OcrApplication(extracted, 0, warnings)
        }
        val selected = engine
        if (selected == null) {
            warnings += "OCR_NOT_CONFIGURED: aucun moteur OCR n'est configuré."
            return OcrApplication(extracted, 0, warnings)
        }
        if (!selected.isAvailable()) {
            warnings += "OCR_UNAVAILABLE: le moteur ${selected.name} n'est pas disponible."
            return OcrApplication(extracted, 0, warnings)
        }
        val versionRecord = document.versions.first { it.version == version }
        val outcome = try {
            selected.recognize(original, versionRecord.mimeType)
        } catch (error: Exception) {
            OcrOutcome.Failed(error.message ?: "Erreur OCR inconnue.")
        }
        return when (outcome) {
            is OcrOutcome.Success -> {
                val order = (extracted.blocks.mapNotNull { it.sourceOrder }.maxOrNull() ?: -1) + 1
                val blocks = TextHeuristics.blocksFromLines(
                    lines = outcome.result.text.lines(),
                    page = 1,
                    startOrder = order,
                    confidence = outcome.result.confidence,
                )
                if (blocks.isEmpty()) {
                    warnings += "OCR_EMPTY: le moteur n'a produit aucun texte utile."
                    OcrApplication(extracted, 0, warnings)
                } else {
                    warnings += outcome.result.warnings
                    val updatedBlocks = extracted.blocks + blocks
                    val engines = if (extracted.ocrEngines.any {
                            it.name == outcome.result.engineName && it.version == outcome.result.engineVersion
                        }
                    ) {
                        extracted.ocrEngines
                    } else {
                        extracted.ocrEngines + OcrEngineInfo(outcome.result.engineName, outcome.result.engineVersion)
                    }
                    val updated = extracted.copy(
                        text = updatedBlocks.mapNotNull { it.text }.joinToString("\n"),
                        blocks = updatedBlocks,
                        warnings = extracted.warnings + ExtractedWarning(
                            code = "OCR_APPLIED",
                            message = "Texte OCR ajouté page 1 avec ${outcome.result.engineName}.",
                            page = 1,
                        ),
                        needsOcrPages = extracted.needsOcrPages.filter { it != 1 },
                        ocrEngines = engines,
                    )
                    OcrApplication(updated, 1, warnings)
                }
            }
            is OcrOutcome.Unavailable -> {
                warnings += "OCR_UNAVAILABLE: ${outcome.reason}"
                OcrApplication(extracted, 0, warnings)
            }
            is OcrOutcome.Failed -> {
                warnings += "OCR_FAILED: ${outcome.reason}"
                OcrApplication(extracted, 0, warnings)
            }
        }
    }
}
