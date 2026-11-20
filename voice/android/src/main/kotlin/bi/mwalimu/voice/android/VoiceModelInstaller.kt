package bi.mwalimu.voice.android

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

data class InstalledVoiceModels(
    val asrDir: File,
    val ttsDir: File,
)

/**
 * Copie les modèles embarqués dans le stockage privé de l'application.
 *
 * Un fichier `.sha256` est écrit à côté de chaque modèle. Au démarrage
 * suivant, le contenu est vérifié avant de réutiliser la copie locale. Cela
 * évite de recopier environ 215 Mo à chaque lancement tout en détectant une
 * copie interrompue ou corrompue.
 */
class VoiceModelInstaller(
    context: Context,
    private val assetRoot: String = "voice",
) {
    private val appContext = context.applicationContext
    private val root = File(appContext.filesDir, assetRoot)
    private val versionFile = File(root, "version.txt")

    fun install(): InstalledVoiceModels {
        ensureCurrentVersion()
        val asrDir = File(root, "asr").apply { mkdirs() }
        val ttsDir = File(root, "tts").apply { mkdirs() }

        copyAsset("$assetRoot/asr/encoder.onnx", File(asrDir, "encoder.onnx"))
        copyAsset("$assetRoot/asr/decoder.onnx", File(asrDir, "decoder.onnx"))
        copyAsset("$assetRoot/asr/joiner.onnx", File(asrDir, "joiner.onnx"))
        copyAsset("$assetRoot/asr/tokens.txt", File(asrDir, "tokens.txt"))
        TTS_ASSETS.forEach { name ->
            copyAsset("$assetRoot/tts/$name", File(ttsDir, name))
        }

        versionFile.writeText(MODEL_SET_VERSION.toString())
        return InstalledVoiceModels(asrDir = asrDir, ttsDir = ttsDir)
    }

    private fun ensureCurrentVersion() {
        val installed = runCatching { versionFile.readText().trim().toInt() }.getOrNull()
        if (installed == MODEL_SET_VERSION) return
        if (root.exists()) {
            root.deleteRecursively()
        }
        root.mkdirs()
    }

    private fun copyAsset(assetPath: String, target: File) {
        target.parentFile?.mkdirs()
        val sidecar = File(target.parentFile, "${target.name}.sha256")

        if (target.isFile && sidecar.isFile) {
            val expected = runCatching { sidecar.readText().trim() }.getOrNull()
            if (!expected.isNullOrBlank() && expected == sha256(target)) {
                return
            }
        }

        val temp = File(target.parentFile, "${target.name}.part")
        val digest = MessageDigest.getInstance("SHA-256")
        var copied = 0L
        try {
            appContext.assets.open(assetPath).use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        copied += read
                    }
                    output.fd.sync()
                }
            }
            if (copied == 0L) {
                throw IllegalStateException("L'asset $assetPath est vide.")
            }
            if (target.exists() && !target.delete()) {
                throw IllegalStateException("Impossible de remplacer ${target.name}.")
            }
            if (!temp.renameTo(target)) {
                throw IllegalStateException("Impossible d'installer ${target.name}.")
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            sidecar.writeText(hash)
            Log.i(TAG, "Modèle vocal installé : ${target.name} ($copied octets)")
        } catch (error: Throwable) {
            temp.delete()
            throw IllegalStateException("Impossible de copier le modèle vocal $assetPath.", error)
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    companion object {
        private const val TAG = "MwalimuVoice"

        // Supertonic 3 int8 est livré en plusieurs graphes ONNX et fichiers
        // de configuration. Ils doivent tous être présents pour que le
        // moteur TTS puisse se charger.
        private val TTS_ASSETS = listOf(
            "duration_predictor.onnx",
            "text_encoder.onnx",
            "vector_estimator.onnx",
            "vocoder.onnx",
            "tts.json",
            "unicode_indexer.bin",
            "voice.bin",
        )

        // À incrémenter dès que les modèles embarqués changent : les anciennes
        // copies privées sont supprimées et remplacées au prochain démarrage.
        private const val MODEL_SET_VERSION = 3
    }
}
