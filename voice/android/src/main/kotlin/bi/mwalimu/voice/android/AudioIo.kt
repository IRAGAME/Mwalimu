package bi.mwalimu.voice.android

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import bi.mwalimu.voice.api.SpeechAudio
import bi.mwalimu.voice.api.VoiceEngineException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Enregistreur mono 16 kHz. Le signal reste en mémoire, aucun fichier
 * temporaire n'est créé.
 */
class MicrophoneRecorder(
    private val context: Context,
    private val sampleRate: Int = 16_000,
) {
    @Volatile
    private var recording = false

    private var audioRecord: AudioRecord? = null
    private var reader: Thread? = null
    private val captured = mutableListOf<ShortArray>()

    @Volatile
    private var endpointListener: (() -> Unit)? = null

    @Volatile
    private var endpointDetector: SpeechEndpointDetector? = null

    @Volatile
    private var endpointNotified = false

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Installe le rappel de fin de parole. Il est appelé depuis le thread
     * lecteur ; l'appelant ne doit donc pas bloquer ni arrêter le micro ici.
     */
    fun setEndpointListener(listener: (() -> Unit)?) {
        endpointListener = listener
    }

    fun start() {
        check(!recording) { "A recording is already active" }
        check(hasPermission()) { "RECORD_AUDIO permission is required" }

        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = if (minBuffer > 0) minBuffer * 2 else 8_192
        val record = try {
            AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                        .setSampleRate(sampleRate)
                        .build(),
                )
                .setBufferSizeInBytes(bufferSize)
                .build()
        } catch (error: Throwable) {
            throw VoiceEngineException("Impossible d'ouvrir le microphone.", error)
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw VoiceEngineException("Le microphone n'est pas disponible.")
        }

        synchronized(captured) { captured.clear() }
        endpointNotified = false
        endpointDetector = SpeechEndpointDetector(sampleRate = sampleRate)
        try {
            record.startRecording()
        } catch (error: Throwable) {
            record.release()
            throw VoiceEngineException("Impossible de démarrer l'enregistrement.", error)
        }

        audioRecord = record
        recording = true
        reader = Thread({ readLoop(record) }, "mwalimu-microphone").apply {
            isDaemon = true
            start()
        }
    }

    fun stop(): SpeechAudio {
        if (!recording && audioRecord == null) {
            throw VoiceEngineException("Aucun enregistrement en cours.")
        }
        recording = false
        val record = audioRecord
        audioRecord = null
        try {
            // Arrêter le périphérique débloque le `read` bloquant du thread
            // lecteur ; on le rejoint ensuite avant de libérer la ressource.
            record?.stop()
        } catch (_: Throwable) {
            // Le périphérique peut déjà être arrêté par le système.
        }
        reader?.join(2_000)
        reader = null
        endpointDetector = null
        endpointListener = null
        record?.release()

        val chunks = synchronized(captured) {
            captured.toList().also { captured.clear() }
        }
        val total = chunks.sumOf { it.size }
        if (total < sampleRate / 4) {
            throw VoiceEngineException("L'enregistrement est trop court.")
        }
        val samples = FloatArray(total)
        var offset = 0
        chunks.forEach { chunk ->
            chunk.forEach { value ->
                samples[offset++] = value / 32_768.0f
            }
        }
        val conditioned = AudioConditioning.condition(
            SpeechAudio(samples = samples, sampleRate = sampleRate),
        ) ?: throw VoiceEngineException(
            "Je n'ai pas entendu de parole. Rapproche-toi du micro et réessaie.",
        )
        return conditioned.audio
    }

    fun cancel() {
        recording = false
        val record = audioRecord
        audioRecord = null
        try {
            record?.stop()
        } catch (_: Throwable) {
            // Rien à faire.
        }
        reader?.join(500)
        reader = null
        endpointDetector = null
        endpointListener = null
        try {
            record?.release()
        } catch (_: Throwable) {
            // Rien à faire.
        }
        synchronized(captured) { captured.clear() }
    }

    private fun readLoop(record: AudioRecord) {
        val buffer = ShortArray(1_024)
        while (recording) {
            val read = try {
                record.read(buffer, 0, buffer.size)
            } catch (_: Throwable) {
                break
            }
            if (read > 0) {
                synchronized(captured) {
                    captured += buffer.copyOf(read)
                }
                if (!endpointNotified) {
                    val detected = endpointDetector?.accept(buffer, read) == true
                    if (detected) {
                        endpointNotified = true
                        // Le rappel lance une coroutine ; il ne doit pas
                        // arrêter le micro depuis le thread lecteur.
                        endpointListener?.invoke()
                    }
                }
            }
        }
    }
}

/**
 * Lecteur PCM flottant. `play` suspend jusqu'à la fin de la lecture ;
 * `stop` interrompt immédiatement l'audio en cours.
 */
class PcmAudioPlayer {
    private val lock = Any()
    private var track: AudioTrack? = null

    @Volatile
    private var stopped = false

    suspend fun play(audio: SpeechAudio) = withContext(Dispatchers.IO) {
        val minBuffer = AudioTrack.getMinBufferSize(
            audio.sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_FLOAT,
        )
        val bufferSize = if (minBuffer > 0) minBuffer * 2 else 8_192
        val player = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setSampleRate(audio.sampleRate)
                        .build(),
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (error: Throwable) {
            throw VoiceEngineException("Impossible d'ouvrir la sortie audio.", error)
        }

        synchronized(lock) {
            stopped = false
            track = player
        }

        try {
            player.play()
            var offset = 0
            while (offset < audio.samples.size && !stopped) {
                coroutineContext.ensureActive()
                val count = minOf(4_096, audio.samples.size - offset)
                val written = player.write(
                    audio.samples,
                    offset,
                    count,
                    AudioTrack.WRITE_BLOCKING,
                )
                if (written <= 0) break
                offset += written
            }
        } finally {
            try {
                player.stop()
            } catch (_: Throwable) {
                // Rien à faire.
            }
            player.release()
            synchronized(lock) {
                if (track === player) track = null
            }
        }
    }

    fun stop() {
        synchronized(lock) {
            stopped = true
            track?.let { player ->
                try {
                    // `stop` débloque aussi une écriture bloquante en cours.
                    player.pause()
                    player.flush()
                    player.stop()
                } catch (_: Throwable) {
                    // Le lecteur peut déjà être libéré.
                }
            }
        }
    }
}

/**
 * Rééchantillonnage linéaire minimal pour ramener une capture externe
 * (par exemple un WAV de test) à la fréquence attendue par le modèle.
 */
fun resampleLinear(
    input: FloatArray,
    fromSampleRate: Int,
    toSampleRate: Int,
): FloatArray {
    require(fromSampleRate > 0 && toSampleRate > 0)
    if (fromSampleRate == toSampleRate || input.isEmpty()) return input
    val outputSize = (input.size.toLong() * toSampleRate / fromSampleRate)
        .coerceAtLeast(1L)
        .toInt()
    val output = FloatArray(outputSize)
    val ratio = fromSampleRate.toDouble() / toSampleRate.toDouble()
    for (index in output.indices) {
        val position = index * ratio
        val left = position.toInt().coerceIn(0, input.lastIndex)
        val right = (left + 1).coerceAtMost(input.lastIndex)
        val fraction = position - left
        output[index] = (input[left] * (1.0 - fraction) + input[right] * fraction).toFloat()
    }
    return output
}
