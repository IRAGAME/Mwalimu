package bi.mwalimu.education.documents.parser

import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.documents.model.DocumentFormat
import bi.mwalimu.education.documents.model.DocumentRecord
import bi.mwalimu.education.documents.model.ExtractedBlock
import bi.mwalimu.education.documents.model.ExtractedBlockKind
import bi.mwalimu.education.documents.model.ExtractedWarning

class ImageDocumentParser(override val format: DocumentFormat) : DocumentParser {
    init {
        require(format == DocumentFormat.JPG || format == DocumentFormat.PNG) {
            "ImageDocumentParser accepte uniquement JPG et PNG"
        }
    }

    override val name = "basic-image"
    override val version = "1.0.0"

    override fun parse(document: DocumentRecord, documentVersion: SemVer, bytes: ByteArray): ParsedDocument {
        val original = document.versions.first { it.version == documentVersion }.originalFilename
        return ParsedDocument(
            pageCount = 1,
            blocks = listOf(
                ExtractedBlock(
                    blockId = TextHeuristics.blockId(0),
                    kind = ExtractedBlockKind.IMAGE,
                    page = 1,
                    imageRef = original,
                    sourceOrder = 0,
                ),
            ),
            warnings = listOf(
                ExtractedWarning(
                    "IMAGE_REQUIRES_OCR",
                    "Image sans texte intégré : un moteur OCR configuré est requis.",
                    1,
                ),
            ),
            needsOcrPages = listOf(1),
        )
    }
}
