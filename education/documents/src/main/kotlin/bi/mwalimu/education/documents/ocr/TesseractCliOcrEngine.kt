package bi.mwalimu.education.documents.ocr

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Optional adapter around a locally installed Tesseract executable.
 *
 * The core never installs, downloads, or invokes Tesseract by default. The
 * language must be configured explicitly; the adapter does not silently choose
 * a language that could produce misleading text for Kirundi sources.
 */
class TesseractCliOcrEngine(
    private val executable: String = System.getenv("TESSERACT")?.takeIf { it.isNotBlank() } ?: "tesseract",
    private val language: String = System.getenv("MWALIMU_OCR_LANG").orEmpty(),
    private val timeoutSeconds: Long = 60,
) : OcrEngine {
    override val name: String = "tesseract-cli"
    override val version: String = "cli"

    override fun isAvailable(): Boolean {
        return try {
            val process = ProcessBuilder(executable, "--version").redirectErrorStream(true).start()
            val completed = process.waitFor(3, TimeUnit.SECONDS)
            if (!completed) process.destroyForcibly()
            completed && process.exitValue() == 0
        } catch (_: Exception) {
            false
        }
    }

    override fun recognize(image: ByteArray, mimeType: String): OcrOutcome {
        if (!isAvailable()) return OcrOutcome.Unavailable("Tesseract n'est pas disponible : $executable")
        if (language.isBlank()) {
            return OcrOutcome.Unavailable(
                "Aucune langue OCR n'est configurée (MWALIMU_OCR_LANG). " +
                    "Aucune langue par défaut n'est choisie pour éviter un texte trompeur.",
            )
        }
        val directory = Files.createTempDirectory("mwalimu-ocr-")
        val suffix = when (mimeType) {
            "image/png" -> ".png"
            "image/jpeg" -> ".jpg"
            else -> ".img"
        }
        val input = directory.resolve("page$suffix")
        return try {
            Files.write(input, image)
            val command = mutableListOf(
                executable,
                input.toAbsolutePath().toString(),
                "stdout",
                "-l",
                language,
                "--psm",
                "6",
                "tsv",
            )
            val process = ProcessBuilder(command).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = Thread {
                process.inputStream.bufferedReader().forEachLine { line ->
                    synchronized(output) { output.append(line).append('\n') }
                }
            }
            reader.start()
            val completed = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!completed) {
                process.destroyForcibly()
                reader.join(1000)
                return OcrOutcome.Failed("OCR interrompu après $timeoutSeconds secondes.")
            }
            reader.join(1000)
            val text = synchronized(output) { output.toString() }
            if (process.exitValue() != 0) {
                return OcrOutcome.Failed("Tesseract a échoué : ${text.take(1000)}")
            }
            val parsed = parseTsv(text)
            if (parsed.first.isBlank()) {
                OcrOutcome.Failed("Tesseract n'a produit aucun texte.")
            } else {
                OcrOutcome.Success(
                    OcrResult(
                        text = parsed.first,
                        confidence = parsed.second,
                        engineName = name,
                        engineVersion = version,
                    ),
                )
            }
        } catch (error: Exception) {
            OcrOutcome.Failed("OCR indisponible : ${error.message}")
        } finally {
            runCatching { Files.deleteIfExists(input) }
            runCatching { Files.deleteIfExists(directory) }
        }
    }

    private fun parseTsv(tsv: String): Pair<String, Double?> {
        val lines = tsv.lineSequence().drop(1).filter { it.isNotBlank() }
        val groups = linkedMapOf<String, MutableList<String>>()
        val confidences = mutableListOf<Double>()
        for (line in lines) {
            val columns = line.split('\t')
            if (columns.size < 12) continue
            val confidence = columns[10].toDoubleOrNull()
            val word = columns[11].trim()
            if (word.isEmpty() || confidence == null || confidence < 0) continue
            val key = "${columns[1]}:${columns[2]}:${columns[3]}:${columns[4]}"
            groups.getOrPut(key) { mutableListOf() } += word
            confidences += (confidence / 100.0).coerceIn(0.0, 1.0)
        }
        val text = groups.values.joinToString("\n") { it.joinToString(" ") }.trim()
        return text to if (confidences.isEmpty()) null else confidences.average()
    }
}
