package bi.mwalimu.education.documents

import bi.mwalimu.education.core.model.ValidationDimensionName
import bi.mwalimu.education.core.model.ValidationRecordStatus
import bi.mwalimu.education.core.model.ValidationState
import bi.mwalimu.education.documents.ingestion.DocumentImportException
import bi.mwalimu.education.documents.ingestion.DocumentImportResult
import bi.mwalimu.education.documents.model.JobStatus
import bi.mwalimu.education.documents.model.ProcessingType
import bi.mwalimu.education.documents.ocr.OcrEngine
import bi.mwalimu.education.documents.ocr.OcrOutcome
import bi.mwalimu.education.documents.ocr.OcrResult
import bi.mwalimu.education.documents.search.DocumentSearchFilters
import bi.mwalimu.education.documents.search.DocumentSearchKind
import bi.mwalimu.education.documents.storage.FilesystemDocumentStore
import bi.mwalimu.education.documents.validation.ValidationDimensionInput
import bi.mwalimu.education.documents.validation.ValidationReviewRequest
import bi.mwalimu.education.core.model.ValidationSubjectType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ParserAndSearchTest {
    @Test
    fun docxAndPptxParsersExtractTextWithoutFabricatingPagination() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val docx = (core.import(textRequest(bytes = docxBytes(), filename = "guide.docx", title = "Guide enseignant")) as DocumentImportResult.Imported).document
            val docxJob = core.process(docx.documentId, type = ProcessingType.PARSE)
            assertEquals(JobStatus.COMPLETED, docxJob.status)
            val docxText = core.extracted(docx.documentId)!!
            assertTrue(docxText.text.contains("Objectif"))
            assertEquals(null, docxText.pageCount)
            assertEquals(null, docxText.blocks.first().page)

            val pptx = (core.import(textRequest(bytes = pptxBytes(), filename = "slides.pptx", title = "Diaporama")) as DocumentImportResult.Imported).document
            val pptxJob = core.process(pptx.documentId, type = ProcessingType.PARSE)
            assertEquals(JobStatus.COMPLETED, pptxJob.status)
            val pptxText = core.extracted(pptx.documentId)!!
            assertEquals(1, pptxText.pageCount)
            assertTrue(pptxText.text.contains("LEÇON 1"))
            assertTrue(pptxText.blocks.all { it.page == 1 })
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun pdfParserExtractsBasicText() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val pdf = (core.import(textRequest(bytes = pdfBytes(), filename = "source.pdf", title = "PDF source")) as DocumentImportResult.Imported).document
            val job = core.process(pdf.documentId, type = ProcessingType.PARSE)
            assertEquals(JobStatus.COMPLETED, job.status)
            val extracted = core.extracted(pdf.documentId)!!
            assertEquals(1, extracted.pageCount)
            assertTrue(extracted.text.contains("CHAPITRE 1"))
            assertTrue(extracted.text.contains("Objectif"))
            assertTrue(extracted.blocks.any { it.page == 1 })
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun textParserUsesExplicitFormFeedsAsPages() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val bytes = "Page une\n\u000CPage deux\n".toByteArray()
            val document = (core.import(textRequest(bytes = bytes, filename = "pages.txt", title = "Pages")) as DocumentImportResult.Imported).document
            core.process(document.documentId, type = ProcessingType.PARSE)
            val extracted = core.extracted(document.documentId)!!
            assertEquals(2, extracted.pageCount)
            assertTrue(extracted.blocks.any { it.kind == bi.mwalimu.education.documents.model.ExtractedBlockKind.PAGE_BREAK })
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun optionalOcrAdapterCanProcessAnImageWithoutBeingMandatory() {
        val root = tempDirectory()
        try {
            val fake = object : OcrEngine {
                override val name = "fake-ocr"
                override val version = "1.0"
                override fun isAvailable() = true
                override fun recognize(image: ByteArray, mimeType: String): OcrOutcome =
                    OcrOutcome.Success(OcrResult("LEÇON 1\nObjectif : Lire une image.", 0.72, name, version))
            }
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline(), ocrEngine = fake)
            val image = (core.import(textRequest(bytes = pngBytes(), filename = "page.png", title = "Image scannée")) as DocumentImportResult.Imported).document
            val job = core.process(image.documentId, type = ProcessingType.FULL)
            assertEquals(JobStatus.COMPLETED, job.status)
            val extracted = core.extracted(image.documentId)!!
            assertTrue(extracted.needsOcrPages.isEmpty())
            assertTrue(extracted.ocrEngines.any { it.name == "fake-ocr" })
            assertTrue(extracted.blocks.any { it.text?.contains("Objectif") == true })
            val proposal = core.proposal(job.resultSummary!!.proposalId!!)!!
            assertTrue(proposal.sourceReferenceIds.isNotEmpty())
            assertTrue(core.sourceReferencesForDocument(image.documentId).any { it.confidence == 0.72 })
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun imageWithoutOcrIsPartiallyCompletedAndExplicitlyReported() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val image = (core.import(textRequest(bytes = pngBytes(), filename = "page.png", title = "Image")) as DocumentImportResult.Imported).document
            val job = core.process(image.documentId, type = ProcessingType.FULL)
            assertEquals(JobStatus.PARTIALLY_COMPLETED, job.status)
            assertTrue(job.warnings.any { it.contains("OCR_NOT_CONFIGURED") })
            assertTrue(core.extracted(image.documentId)!!.needsOcrPages.contains(1))
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun searchFiltersAndKindsAreOfflineAndDeterministic() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val document = (core.import(textRequest()) as DocumentImportResult.Imported).document
            core.process(document.documentId)
            assertTrue(core.search("lecture", DocumentSearchFilters(grade = "G2")).isEmpty())
            val filtered = core.search("lecture", DocumentSearchFilters(grade = "G1", language = "rn"))
            assertTrue(filtered.isNotEmpty())
            assertTrue(filtered.all { it.documentId == document.documentId })
            val references = core.search("source", DocumentSearchFilters(kinds = setOf(DocumentSearchKind.SOURCE_REFERENCE)))
            assertTrue(references.isEmpty() || references.all { it.kind == DocumentSearchKind.SOURCE_REFERENCE })
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun formatMismatchAndUnsupportedExtensionAreRejected() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            try {
                core.import(textRequest(bytes = pngBytes(), filename = "faux.txt", title = "Faux"))
                fail("Un fichier PNG renommé en TXT aurait dû être refusé")
            } catch (error: DocumentImportException) {
                assertEquals("FORMAT_MISMATCH", error.code)
            }
            try {
                core.import(textRequest(bytes = "abc".toByteArray(), filename = "fichier.exe", title = "Exécutable"))
                fail("Une extension inconnue aurait dû être refusée")
            } catch (error: DocumentImportException) {
                assertEquals("UNSUPPORTED_FORMAT", error.code)
            }
        } finally {
            deleteTree(root)
        }
    }

    @Test
    fun independentValidationDimensionsAggregateExplicitly() {
        val root = tempDirectory()
        try {
            val core = DocumentCore(FilesystemDocumentStore(root), FixedTimeline())
            val document = (core.import(textRequest()) as DocumentImportResult.Imported).document
            val approved = core.review(
                ValidationReviewRequest(
                    subjectType = ValidationSubjectType.DOCUMENT,
                    subjectId = document.documentId.value,
                    subjectVersion = document.currentVersion,
                    dimensions = listOf(
                        ValidationDimensionInput(ValidationDimensionName.TECHNICAL, ValidationState.PASS),
                        ValidationDimensionInput(ValidationDimensionName.RIGHTS, ValidationState.PASS),
                    ),
                    reviewerIdentity = "Réviseur",
                    comments = listOf("Conforme"),
                ),
            )
            assertEquals(ValidationRecordStatus.APPROVED, approved.overallStatus)
            assertEquals(
                bi.mwalimu.education.core.model.SourceValidationStatus.VERIFIED,
                core.document(document.documentId)!!.validationStatus,
            )
            val revoked = core.revoke(approved.recordId, "Comité", "Retrait pour vérification")
            assertEquals(ValidationRecordStatus.REVOKED, revoked.overallStatus)
            assertEquals(
                bi.mwalimu.education.core.model.SourceValidationStatus.REJECTED,
                core.document(document.documentId)!!.validationStatus,
            )
            val rejected = core.review(
                ValidationReviewRequest(
                    subjectType = ValidationSubjectType.DOCUMENT,
                    subjectId = document.documentId.value,
                    subjectVersion = document.currentVersion,
                    dimensions = listOf(
                        ValidationDimensionInput(ValidationDimensionName.TECHNICAL, ValidationState.PASS),
                        ValidationDimensionInput(ValidationDimensionName.RIGHTS, ValidationState.FAIL),
                    ),
                    reviewerIdentity = "Réviseur",
                    comments = listOf("Droits insuffisants"),
                ),
            )
            assertEquals(ValidationRecordStatus.REJECTED, rejected.overallStatus)
            assertEquals(
                bi.mwalimu.education.core.model.SourceValidationStatus.REJECTED,
                core.document(document.documentId)!!.validationStatus,
            )
            assertTrue(core.report().totalDocuments == 1)
        } finally {
            deleteTree(root)
        }
    }
}
