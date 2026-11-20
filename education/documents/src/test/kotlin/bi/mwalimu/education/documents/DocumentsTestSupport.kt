package bi.mwalimu.education.documents

import bi.mwalimu.education.core.model.ContentRights
import bi.mwalimu.education.core.model.CopyrightStatus
import bi.mwalimu.education.core.model.LanguageTag
import bi.mwalimu.education.documents.ingestion.ImportDocumentRequest
import bi.mwalimu.education.documents.model.DocumentType
import bi.mwalimu.education.documents.util.Timeline
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal class FixedTimeline(private val value: String = "2026-01-02T10:00:00Z") : Timeline {
    override fun now(): String = value
}

internal fun testRights(processing: Boolean = true, redistribution: Boolean = true): ContentRights =
    ContentRights(
        licenseName = "CC-BY-4.0",
        licenseUrl = "https://creativecommons.org/licenses/by/4.0/",
        copyrightStatus = CopyrightStatus.OPEN_LICENSE,
        processingAllowed = processing,
        redistributionAllowed = redistribution,
        attributionRequired = true,
        usageRestrictions = emptyList(),
    )

internal fun textRequest(
    bytes: ByteArray = "CHAPITRE 1\nObjectif : Lire une phrase.\nExercice : Relire.\n".toByteArray(),
    filename: String = "programme.txt",
    title: String = "Programme de lecture",
    documentType: DocumentType = DocumentType.CURRICULUM,
    rights: ContentRights = testRights(),
): ImportDocumentRequest = ImportDocumentRequest(
    bytes = bytes,
    originalFilename = filename,
    title = title,
    documentType = documentType,
    language = LanguageTag.KIRUNDI,
    rights = rights,
    country = "BI",
    educationLevel = "FONDAMENTAL",
    grade = "G1",
    subject = "KIR",
    author = "Auteur test",
    publisher = "Éditeur test",
    sourceInstitution = "Institution test",
    importedBy = "test",
    origin = "fixture",
    notes = "Fixture de test",
)

internal fun tempDirectory(): Path = Files.createTempDirectory("mwalimu-documents-test-")

internal fun deleteTree(path: Path) {
    if (!Files.exists(path)) return
    Files.walk(path).use { stream -> stream.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) } }
}

internal fun docxBytes(
    paragraphs: List<String> = listOf("CHAPITRE 1", "Objectif : Lire un texte."),
): ByteArray = zip(
    "word/document.xml" to """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
          <w:body>
            ${paragraphs.joinToString("") { "<w:p><w:r><w:t>${escape(it)}</w:t></w:r></w:p>" }}
          </w:body>
        </w:document>
    """.trimIndent(),
)

internal fun pptxBytes(): ByteArray = zip(
    "ppt/presentation.xml" to "<?xml version=\"1.0\"?><p:presentation xmlns:p=\"http://schemas.openxmlformats.org/presentationml/2006/main\"/>",
    "ppt/slides/slide1.xml" to """
        <?xml version="1.0" encoding="UTF-8"?>
        <p:sld xmlns:p="http://schemas.openxmlformats.org/presentationml/2006/main"
               xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
          <p:cSld><p:spTree>
            <p:sp>
              <p:txBody><a:p><a:r><a:t>LEÇON 1</a:t></a:r></a:p></p:txBody>
            </p:sp>
            <p:sp>
              <p:txBody>
                <a:p><a:r><a:t>Objectif : Écouter.</a:t></a:r></a:p>
                <a:p><a:r><a:t>Exercice : Répéter.</a:t></a:r></a:p>
              </p:txBody>
            </p:sp>
          </p:spTree></p:cSld>
        </p:sld>
    """.trimIndent(),
)

internal fun pdfBytes(): ByteArray {
    val content = "BT /F1 12 Tf 72 720 Td (CHAPITRE 1) Tj T* (Objectif : Lire un pdf.) Tj ET"
    return """
        %PDF-1.4
        1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj
        2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj
        3 0 obj << /Type /Page /Parent 2 0 R /Contents 4 0 R >> endobj
        4 0 obj << /Length ${content.length} >> stream
        $content
        endstream endobj
        trailer << /Root 1 0 R >>
        %%EOF
    """.trimIndent().toByteArray(Charsets.ISO_8859_1)
}

internal fun pngBytes(): ByteArray {
    // The importer validates the PNG signature. The fake OCR adapter does not
    // decode pixels, so a signature-only fixture keeps the test independent of
    // image libraries.
    return byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
}

private fun zip(vararg entries: Pair<String, String>): ByteArray {
    val output = ByteArrayOutputStream()
    ZipOutputStream(output).use { zip ->
        for ((name, text) in entries) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(text.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }
    return output.toByteArray()
}

private fun escape(value: String): String =
    value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
