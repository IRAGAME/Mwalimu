package bi.mwalimu.voice.android

import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import bi.mwalimu.voice.api.SpeechAudio
import bi.mwalimu.voice.api.SpeechRecognizerEngine
import bi.mwalimu.voice.api.SpeechTranscript
import bi.mwalimu.voice.api.VoiceEngineException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Reconnaisseur français hors ligne basé sur le modèle zipformer Kroko.
 *
 * Le modèle est volontairement chargé depuis `filesDir` : sherpa-onnx a besoin
 * d'un chemin de fichier réel, pas d'une entrée d'AssetManager.
 */
class SherpaSpeechRecognizer(
    private val modelDir: File,
    private val numThreads: Int = 2,
) : SpeechRecognizerEngine {
    private val mutex = Mutex()

    private val recognizerDelegate = lazy {
        val encoder = File(modelDir, "encoder.onnx")
        val decoder = File(modelDir, "decoder.onnx")
        val joiner = File(modelDir, "joiner.onnx")
        val tokens = File(modelDir, "tokens.txt")
        listOf(encoder, decoder, joiner, tokens).forEach { file ->
            if (!file.isFile || file.length() == 0L) {
                throw VoiceEngineException("Modèle ASR incomplet : ${file.name} manquant.")
            }
        }

        try {
            val config = OnlineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
                modelConfig = OnlineModelConfig(
                    transducer = OnlineTransducerModelConfig(
                        encoder = encoder.absolutePath,
                        decoder = decoder.absolutePath,
                        joiner = joiner.absolutePath,
                    ),
                    tokens = tokens.absolutePath,
                    numThreads = numThreads,
                    debug = false,
                    provider = "cpu",
                    modelType = "zipformer2",
                ),
                enableEndpoint = false,
                // Le beam search explore plusieurs hypothèses et corrige
                // davantage les confusions acoustiques qu'un greedy_search,
                // au prix d'un coût CPU modéré.
                decodingMethod = "modified_beam_search",
                maxActivePaths = 4,
            )
            Log.i(TAG, "Chargement du modèle ASR : ${encoder.absolutePath}")
            OnlineRecognizer(null, config).also {
                Log.i(TAG, "Modèle ASR chargé.")
            }
        } catch (error: Throwable) {
            throw VoiceEngineException("Impossible de charger le modèle ASR.", error)
        }
    }
    private val recognizer: OnlineRecognizer by recognizerDelegate

    override suspend fun transcribe(audio: SpeechAudio): SpeechTranscript =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                val resampled = resampleLinear(audio.samples, audio.sampleRate, SAMPLE_RATE)
                val samples = padForStreamingRecognition(resampled, SAMPLE_RATE)
                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(samples, SAMPLE_RATE)
                    stream.inputFinished()
                    while (recognizer.isReady(stream)) {
                        recognizer.decode(stream)
                    }
                    val result = recognizer.getResult(stream)
                    SpeechTranscript(
                        text = result.text.trim(),
                        language = "fr",
                        confidence = confidenceFromTokenLogProbs(result.ysProbs),
                    )
                } catch (error: Throwable) {
                    throw VoiceEngineException("La transcription a échoué.", error)
                } finally {
                    stream.release()
                }
            }
        }

    override fun close() {
        if (recognizerDelegate.isInitialized()) recognizer.release()
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val TAG = "MwalimuVoice"
    }
}
