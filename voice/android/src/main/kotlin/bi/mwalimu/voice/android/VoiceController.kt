package bi.mwalimu.voice.android

import android.content.Context
import android.util.Log
import bi.mwalimu.voice.api.SpeechAudio
import bi.mwalimu.voice.api.SpeechRecognizerEngine
import bi.mwalimu.voice.api.SpeechSynthesizer
import bi.mwalimu.voice.api.VoiceEngineException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger

enum class VoiceStatus {
    IDLE,
    PREPARING,
    READY,
    RECORDING,
    TRANSCRIBING,
    SPEAKING,
    ERROR,
}

data class VoiceUiState(
    val status: VoiceStatus = VoiceStatus.IDLE,
    val error: String? = null,
    /** Confiance acoustique de la dernière transcription, si disponible. */
    val transcriptConfidence: Float? = null,
    /**
     * Avertissement à afficher quand la transcription est douteuse. Il ne
     * bloque pas l'envoi : l'élève garde la main sur le texte.
     */
    val transcriptWarning: String? = null,
    /**
     * Dernière transcription réussie. L'UI l'observe via
     * [transcriptRevision] pour remplir le champ même quand l'arrêt a été
     * automatique.
     */
    val lastTranscript: String? = null,
    /** Incrémenté à chaque nouvelle transcription réussie. */
    val transcriptRevision: Long = 0,
) {
    val isRecording: Boolean get() = status == VoiceStatus.RECORDING
    val isTranscribing: Boolean get() = status == VoiceStatus.TRANSCRIBING
    val isSpeaking: Boolean get() = status == VoiceStatus.SPEAKING
    val isPreparing: Boolean get() = status == VoiceStatus.PREPARING
}

/**
 * Façade UI du moteur vocal.
 *
 * Elle possède le microphone, le lecteur audio et les deux moteurs sherpa.
 * Les captures et les synthèses restent strictement locales.
 */
class VoiceController(
    context: Context,
    private val installer: VoiceModelInstaller = VoiceModelInstaller(context),
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prepareMutex = Mutex()
    private val transcriptionMutex = Mutex()
    private val recognizerMutex = Mutex()
    private val synthesizerMutex = Mutex()
    private val recorder = MicrophoneRecorder(appContext)
    private val player = PcmAudioPlayer()
    private val speechRequest = AtomicInteger(0)

    private var models: InstalledVoiceModels? = null
    private var recognizer: SpeechRecognizerEngine? = null
    private var synthesizer: SpeechSynthesizer? = null

    private val _state = MutableStateFlow(VoiceUiState())
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    suspend fun prepare() {
        if (models != null) return
        prepareMutex.withLock {
            if (models != null) return@withLock
            _state.update { it.copy(status = VoiceStatus.PREPARING, error = null) }
            try {
                models = withContext(Dispatchers.IO) { installer.install() }
                _state.update { it.copy(status = VoiceStatus.READY) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                fail(error)
            }
        }
    }

    /**
     * Charge le modèle de synthèse sans lire de texte.
     *
     * Le chargement Supertonic prend plusieurs secondes sur les appareils
     * lents. Le faire au démarrage évite que le premier mot du cours soit
     * précédé d'un long silence.
     */
    suspend fun prepareSpeech() {
        if (_state.value.isRecording || _state.value.isTranscribing) return
        try {
            ensureModels()
            ensureSynthesizer()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            fail(error)
        }
    }

    fun startRecording(): Boolean {
        if (!recorder.hasPermission()) {
            _state.update {
                it.copy(
                    status = VoiceStatus.READY,
                    error = "Autorise le microphone pour parler à MWALIMU.",
                )
            }
            return false
        }
        speechRequest.incrementAndGet()
        player.stop()
        return try {
            // La fin de parole est détectée dans le module voix, puis la
            // transcription continue dans la portée du contrôleur : elle ne
            // dépend pas de l'écran qui a lancé l'enregistrement.
            recorder.setEndpointListener {
                scope.launch { stopRecordingAndTranscribe() }
            }
            recorder.start()
            _state.update {
                it.copy(
                    status = VoiceStatus.RECORDING,
                    error = null,
                    transcriptConfidence = null,
                    transcriptWarning = null,
                )
            }
            true
        } catch (error: Throwable) {
            fail(error)
            false
        }
    }

    suspend fun stopRecordingAndTranscribe(): String? = transcriptionMutex.withLock {
        stopAndTranscribeLocked()
    }

    /**
     * Arrêt manuel non bloquant. La transcription continue même si l'écran est
     * recréé ; l'UI récupère le texte via [VoiceUiState.transcriptRevision].
     */
    fun stopRecordingAndTranscribeAsync() {
        scope.launch { stopRecordingAndTranscribe() }
    }

    private suspend fun stopAndTranscribeLocked(): String? {
        if (_state.value.status != VoiceStatus.RECORDING) {
            recorder.cancel()
            return null
        }
        val audio = try {
            recorder.stop()
        } catch (error: Throwable) {
            fail(error)
            return null
        }
        _state.update { it.copy(status = VoiceStatus.TRANSCRIBING, error = null) }
        return try {
            ensureModels()
            val engine = ensureRecognizer()
            val result = engine.transcribe(audio)
            val transcript = result.text.trim()
            if (transcript.isBlank()) {
                throw VoiceEngineException("Je n'ai pas compris. Réessaie en parlant un peu plus fort.")
            }
            val confidence = result.confidence
            val warning = if (confidence != null && confidence < LOW_CONFIDENCE_THRESHOLD) {
                "Je ne suis pas sûr d'avoir bien entendu. Vérifie le texte avant d'envoyer."
            } else {
                null
            }
            _state.update {
                it.copy(
                    status = VoiceStatus.READY,
                    transcriptConfidence = confidence,
                    transcriptWarning = warning,
                    lastTranscript = transcript,
                    transcriptRevision = it.transcriptRevision + 1,
                )
            }
            transcript
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            fail(error)
            null
        } finally {
            if (_state.value.status == VoiceStatus.TRANSCRIBING) {
                _state.update { it.copy(status = VoiceStatus.READY) }
            }
        }
    }

    fun cancelRecording() {
        recorder.cancel()
        if (_state.value.status == VoiceStatus.RECORDING) {
            _state.update { it.copy(status = VoiceStatus.READY) }
        }
    }

    /**
     * Synthétise et lit le texte. Retourne `false` si la lecture a été
     * interrompue ou si le moteur a échoué.
     */
    suspend fun speak(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty()) return false
        // Une réponse de plusieurs phrases est lue progressivement : la
        // première phrase démarre dès qu'elle est prête, puis les suivantes
        // sont synthétisées pendant la lecture. Cela évite d'attendre la
        // génération complète d'une longue explication.
        val segments = splitForSpeech(clean)
        if (segments.size > 1) return speakSequence(segments)
        // Une réponse qui arrive pendant une nouvelle dictée ne doit pas
        // interrompre le microphone ni remplacer l'état RECORDING.
        if (_state.value.isRecording || _state.value.isTranscribing) return false
        val request = speechRequest.incrementAndGet()
        player.stop()
        _state.update { current ->
            if (current.isRecording || current.isTranscribing) {
                current
            } else {
                current.copy(status = VoiceStatus.SPEAKING, error = null)
            }
        }
        if (_state.value.isRecording || _state.value.isTranscribing) return false
        return try {
            ensureModels()
            val engine = ensureSynthesizer()
            val audio = engine.synthesize(clean)
            if (speechRequest.get() != request) return false
            player.play(audio)
            if (speechRequest.get() != request) return false
            _state.update { it.copy(status = VoiceStatus.READY) }
            true
        } catch (error: CancellationException) {
            player.stop()
            if (speechRequest.get() == request) {
                _state.update { it.copy(status = VoiceStatus.READY) }
            }
            throw error
        } catch (error: Throwable) {
            player.stop()
            fail(error)
            false
        }
    }

    /**
     * Lit une séquence de textes sans silence de synthèse entre les segments.
     *
     * Le segment suivant est synthétisé pendant la lecture du segment courant.
     * [onSegmentStarted] est appelé au moment où l'audio du segment commence,
     * ce qui permet à l'interface de synchroniser les sous-titres.
     */
    suspend fun speakSequence(
        texts: List<String>,
        startIndex: Int = 0,
        onSegmentStarted: (Int) -> Unit = {},
    ): Boolean {
        val cleaned = texts.map { it.trim() }
        if (cleaned.isEmpty() || startIndex !in cleaned.indices) return false
        if (cleaned.any { it.isEmpty() }) return false
        val chunks = buildSpeechChunks(cleaned, startIndex) ?: return false
        // Une réponse qui arrive pendant une nouvelle dictée ne doit pas
        // interrompre le microphone ni remplacer l'état RECORDING.
        if (_state.value.isRecording || _state.value.isTranscribing) return false
        val request = speechRequest.incrementAndGet()
        player.stop()
        _state.update { current ->
            if (current.isRecording || current.isTranscribing) {
                current
            } else {
                current.copy(status = VoiceStatus.PREPARING, error = null)
            }
        }
        if (_state.value.isRecording || _state.value.isTranscribing) return false
        var nextAudio: Deferred<SpeechAudio>? = null
        try {
            ensureModels()
            val engine = ensureSynthesizer()
            var currentAudio = engine.synthesize(chunks.first().text)
            if (speechRequest.get() != request) return false
            _state.update { it.copy(status = VoiceStatus.SPEAKING) }
            nextAudio = if (chunks.size > 1) {
                scope.async { engine.synthesize(chunks[1].text) }
            } else {
                null
            }
            var previousSegment = -1
            for (index in chunks.indices) {
                if (speechRequest.get() != request) return false
                val chunk = chunks[index]
                if (chunk.segmentIndex != previousSegment) {
                    onSegmentStarted(chunk.segmentIndex)
                    previousSegment = chunk.segmentIndex
                }
                player.play(currentAudio)
                if (speechRequest.get() != request) return false
                if (index == chunks.lastIndex) break
                currentAudio = nextAudio?.await() ?: return false
                nextAudio = if (index + 2 < chunks.size) {
                    scope.async { engine.synthesize(chunks[index + 2].text) }
                } else {
                    null
                }
            }
            _state.update { it.copy(status = VoiceStatus.READY) }
            return true
        } catch (error: CancellationException) {
            player.stop()
            if (speechRequest.get() == request) {
                _state.update { it.copy(status = VoiceStatus.READY) }
            }
            throw error
        } catch (error: Throwable) {
            player.stop()
            fail(error)
            return false
        } finally {
            nextAudio?.cancel()
        }
    }

    fun stopSpeaking() {
        speechRequest.incrementAndGet()
        player.stop()
        if (_state.value.status == VoiceStatus.SPEAKING || _state.value.status == VoiceStatus.PREPARING) {
            _state.update { it.copy(status = VoiceStatus.READY) }
        }
    }

    fun close() {
        speechRequest.incrementAndGet()
        recorder.cancel()
        player.stop()
        recognizer?.close()
        recognizer = null
        synthesizer?.close()
        synthesizer = null
        scope.cancel()
    }

    private suspend fun ensureModels(): InstalledVoiceModels {
        prepare()
        return models ?: throw VoiceEngineException("Les modèles vocaux ne sont pas installés.")
    }

    private suspend fun ensureRecognizer(): SpeechRecognizerEngine {
        recognizer?.let { return it }
        return recognizerMutex.withLock {
            recognizer ?: withContext(Dispatchers.IO) {
                val installed = ensureModels()
                SherpaSpeechRecognizer(installed.asrDir)
            }.also { recognizer = it }
        }
    }

    private suspend fun ensureSynthesizer(): SpeechSynthesizer {
        synthesizer?.let { return it }
        return synthesizerMutex.withLock {
            synthesizer ?: withContext(Dispatchers.IO) {
                val installed = ensureModels()
                SherpaSpeechSynthesizer(installed.ttsDir)
            }.also { synthesizer = it }
        }
    }

    private fun fail(error: Throwable) {
        val message = when (error) {
            is VoiceEngineException -> error.message
            else -> error.message
        }?.takeIf { it.isNotBlank() } ?: "Le moteur vocal a échoué."
        Log.e(TAG, "Échec du moteur vocal : $message", error)
        _state.update { it.copy(status = VoiceStatus.ERROR, error = message) }
    }

    private companion object {
        const val TAG = "MwalimuVoice"

        // Seuil volontairement prudent : il ne sert qu'à déclencher une
        // demande de vérification, jamais à bloquer une question. Il devra
        // être recalibré sur de vraies voix d'élèves.
        const val LOW_CONFIDENCE_THRESHOLD = 0.45f
    }
}
