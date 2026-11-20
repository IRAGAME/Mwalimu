package bi.mwalimu.voice.android

import android.util.Log
import bi.mwalimu.voice.api.SpeechAudio
import bi.mwalimu.voice.api.SpeechSynthesizer
import bi.mwalimu.voice.api.VoiceEngineException
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Synthèse française hors ligne avec Supertonic 3.
 *
 * Le modèle est un ensemble de graphes ONNX (prédicteur de durée, encodeur
 * de texte, estimateur de vecteurs et vocodeur) accompagné d'un index
 * Unicode et d'un fichier de styles de voix. Aucun service TTS Android et
 * aucune phonémisation externe ne sont utilisés.
 */
class SherpaSpeechSynthesizer(
    private val modelDir: File,
    private val language: String = "fr",
    private val numThreads: Int = 2,
    /**
     * Facteur de vitesse : 1.0 = débit natif du modèle.
     * 0.95 garde une parole naturelle tout en restant accessible aux élèves.
     */
    private val speechSpeed: Float = 0.95f,
    /**
     * Voix Supertonic : 0 à 4 = F1 à F5, 5 à 9 = M1 à M5.
     * F1 conserve une voix féminine proche de l'ancienne voix Piper.
     */
    private val speakerId: Int = 0,
    /**
     * Nombre d'étapes de débruitage. Cinq étapes donnent une voix naturelle
     * avec un temps de génération mesuré sous la durée de l'audio sur le
     * matériel de test, ce qui évite de faire attendre l'élève.
     */
    private val numSteps: Int = 5,
) : SpeechSynthesizer {
    private val mutex = Mutex()

    private val requiredFiles = listOf(
        "duration_predictor.onnx",
        "text_encoder.onnx",
        "vector_estimator.onnx",
        "vocoder.onnx",
        "tts.json",
        "unicode_indexer.bin",
        "voice.bin",
    )

    private val ttsDelegate = lazy {
        requiredFiles.forEach { name ->
            val file = File(modelDir, name)
            if (!file.isFile || file.length() == 0L) {
                throw VoiceEngineException("Modèle TTS incomplet : ${file.name} manquant.")
            }
        }
        try {
            Log.i(TAG, "Chargement du modèle TTS Supertonic : ${modelDir.absolutePath}")
            val supertonic = OfflineTtsSupertonicModelConfig(
                durationPredictor = File(modelDir, "duration_predictor.onnx").absolutePath,
                textEncoder = File(modelDir, "text_encoder.onnx").absolutePath,
                vectorEstimator = File(modelDir, "vector_estimator.onnx").absolutePath,
                vocoder = File(modelDir, "vocoder.onnx").absolutePath,
                ttsJson = File(modelDir, "tts.json").absolutePath,
                unicodeIndexer = File(modelDir, "unicode_indexer.bin").absolutePath,
                voiceStyle = File(modelDir, "voice.bin").absolutePath,
            )
            val config = OfflineTtsConfig(
                model = OfflineTtsModelConfig(
                    supertonic = supertonic,
                    numThreads = numThreads,
                    debug = false,
                    provider = "cpu",
                ),
            )
            OfflineTts(null, config).also {
                Log.i(
                    TAG,
                    "Modèle TTS chargé (${it.sampleRate()} Hz, " +
                        "${it.numSpeakers()} voix, langue=$language).",
                )
            }
        } catch (error: Throwable) {
            throw VoiceEngineException("Impossible de charger le modèle TTS.", error)
        }
    }
    private val tts: OfflineTts by ttsDelegate

    override suspend fun synthesize(text: String): SpeechAudio = withContext(Dispatchers.Default) {
        val clean = text.trim()
        if (clean.isEmpty()) throw VoiceEngineException("Le texte à lire est vide.")
        val normalized = normalizeFrenchForSpeech(clean)
        mutex.withLock {
            val config = GenerationConfig(
                speed = speechSpeed,
                sid = speakerId,
                numSteps = numSteps,
            ).apply {
                // Supertonic attend le code de langue dans `extra`, et non
                // dans un champ dédié de la configuration Kotlin.
                extra = mapOf("lang" to language)
            }
            Log.i(
                TAG,
                "Synthèse Supertonic de ${clean.length} caractères " +
                    "(${normalized.length} après normalisation, voix=$speakerId, " +
                    "vitesse=$speechSpeed, étapes=$numSteps).",
            )
            val audio = try {
                tts.generateWithConfig(text = normalized, config = config)
            } catch (error: Throwable) {
                throw VoiceEngineException("La génération audio a échoué.", error)
            }
            if (audio.samples.isEmpty()) {
                throw VoiceEngineException("Le moteur TTS n'a produit aucun échantillon.")
            }
            trimSpeechEdges(
                SpeechAudio(samples = audio.samples, sampleRate = audio.sampleRate),
            )
        }
    }

    override fun close() {
        if (ttsDelegate.isInitialized()) tts.free()
    }

    private companion object {
        const val TAG = "MwalimuVoice"
    }
}
