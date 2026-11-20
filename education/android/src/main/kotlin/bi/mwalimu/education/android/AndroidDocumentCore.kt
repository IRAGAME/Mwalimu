package bi.mwalimu.education.android

import android.content.Context
import bi.mwalimu.education.documents.DocumentCore
import bi.mwalimu.education.documents.ocr.OcrEngine
import java.io.File

/**
 * Opens the offline document repository under the application's private files
 * directory. No Android API is required by the documents module itself; this
 * adapter only chooses a writable location. OCR remains an optional adapter.
 */
fun createDocumentCore(
    context: Context,
    directoryName: String = "documents",
    ocrEngine: OcrEngine? = null,
): DocumentCore = DocumentCore.open(
    File(context.filesDir, directoryName).toPath(),
    ocrEngine = ocrEngine,
)
