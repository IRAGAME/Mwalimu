package bi.mwalimu.app

import android.Manifest
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import bi.mwalimu.voice.android.MicrophoneRecorder
import bi.mwalimu.voice.android.SherpaSpeechRecognizer
import bi.mwalimu.voice.android.SherpaSpeechSynthesizer
import bi.mwalimu.voice.android.VoiceController
import bi.mwalimu.voice.android.VoiceModelInstaller
import bi.mwalimu.voice.android.VoiceStatus
import bi.mwalimu.voice.api.SpeechAudio
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Vérifie sur un appareil Android réel que les deux moteurs embarqués
 * fonctionnent sans service système ni réseau.
 */
@RunWith(AndroidJUnit4::class)
class VoiceEngineInstrumentedTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext

    @Test
    fun transcribesBundledFrenchAudio() = runBlocking {
        val models = VoiceModelInstaller(targetContext).install()
        val audio = instrumentation.context.assets
            .open("voice/asr/test_fr.wav")
            .use(::readPcm16Wav)
        val engine = SherpaSpeechRecognizer(models.asrDir)
        try {
            val result = engine.transcribe(audio)
            val transcript = result.text
            Log.i(
                TAG,
                "Transcription ASR de test : $transcript (confiance=${result.confidence})",
            )
            val normalized = transcript.lowercase()
            assertTrue(
                "Transcription inattendue : $transcript",
                normalized.contains("demandez") && normalized.contains("pays"),
            )
            assertNotNull("Le moteur ASR doit fournir une confiance.", result.confidence)
            assertTrue(
                "Confiance ASR hors bornes : ${result.confidence}",
                result.confidence!! in 0f..1f,
            )
        } finally {
            engine.close()
        }
    }

    @Test
    fun recordsFromMicrophone() {
        instrumentation.uiAutomation.grantRuntimePermission(
            targetContext.packageName,
            Manifest.permission.RECORD_AUDIO,
        )
        val recorder = MicrophoneRecorder(targetContext)
        try {
            recorder.start()
            Thread.sleep(1_200)
            val audio = recorder.stop()
            Log.i(
                TAG,
                "Capture micro de test : ${audio.samples.size} échantillons à ${audio.sampleRate} Hz",
            )
            assertTrue(
                "Capture micro trop courte : ${audio.samples.size} échantillons",
                audio.samples.size >= audio.sampleRate / 2,
            )
        } finally {
            recorder.cancel()
        }
    }

    @Test
    fun synthesizesFrenchAudio() = runBlocking {
        val models = VoiceModelInstaller(targetContext).install()
        val engine = SherpaSpeechSynthesizer(models.ttsDir)
        try {
            val audio = engine.synthesize("Bonjour, aujourd'hui nous allons apprendre les fractions.")
            Log.i(
                TAG,
                "Synthèse TTS de test : ${audio.samples.size} échantillons à ${audio.sampleRate} Hz",
            )
            assertTrue(audio.samples.isNotEmpty())
            assertTrue(audio.durationSeconds > 0.5)
        } finally {
            engine.close()
        }
    }

    @Test
    fun synthesizesAndTranscribesSupertonicFrench() = runBlocking {
        val models = VoiceModelInstaller(targetContext).install()
        val text = "Bonjour, aujourd'hui nous allons apprendre les fractions."
        val tts = SherpaSpeechSynthesizer(
            modelDir = models.ttsDir,
            numThreads = 2,
            numSteps = 5,
        )
        try {
            tts.synthesize("Échauffement du moteur vocal.")
            val started = System.nanoTime()
            val audio = tts.synthesize(text)
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            Log.i(
                TAG,
                "BENCH TTS Supertonic 5 étapes : ${elapsedMs} ms pour " +
                    "${audio.samples.size} échantillons à ${audio.sampleRate} Hz " +
                    "(${audio.durationSeconds} s d'audio).",
            )
            writePcm16Wav(audio, File(targetContext.getExternalFilesDir(null), "supertonic-fr.wav"))
            val asr = SherpaSpeechRecognizer(models.asrDir)
            try {
                val transcript = asr.transcribe(audio)
                Log.i(TAG, "TTS Supertonic -> ASR : ${transcript.text}")
                assertTrue("Transcription TTS vide", transcript.text.isNotBlank())
                assertTrue(
                    "La voix synthétique n'est pas intelligible : ${transcript.text}",
                    transcript.text.lowercase().contains("fraction"),
                )
            } finally {
                asr.close()
            }
        } finally {
            tts.close()
        }
    }

    @Test
    fun speaksMultiSentenceAnswerWithProgressiveSynthesis() = runBlocking {
        val controller = VoiceController(targetContext)
        try {
            controller.prepare()
            val started = System.nanoTime()
            val spoken = controller.speak(
                "La phrase déclarative donne une information. " +
                    "La phrase interrogative pose une question.",
            )
            val elapsedMs = (System.nanoTime() - started) / 1_000_000
            Log.i(TAG, "Lecture Supertonic multi-phrases : ${elapsedMs} ms.")
            assertTrue("La lecture multi-phrases a échoué.", spoken)
            assertTrue(
                "État final inattendu : ${controller.state.value.status}",
                controller.state.value.status == VoiceStatus.READY,
            )
        } finally {
            controller.close()
        }
    }

    private fun writePcm16Wav(audio: SpeechAudio, file: File) {
        file.parentFile?.mkdirs()
        val dataSize = audio.samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + dataSize)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1)
        header.putShort(1)
        header.putInt(audio.sampleRate)
        header.putInt(audio.sampleRate * 2)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(dataSize)
        java.io.FileOutputStream(file).use { output ->
            output.write(header.array())
            val pcm = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            audio.samples.forEach { sample ->
                val value = (sample.coerceIn(-1f, 1f) * 32_767f).toInt().toShort()
                pcm.putShort(value)
            }
            output.write(pcm.array())
        }
        Log.i(TAG, "Échantillon TTS écrit : ${file.absolutePath}")
    }

    private fun readPcm16Wav(input: InputStream): SpeechAudio {
        val bytes = input.readBytes()
        require(bytes.size > 44 && String(bytes, 0, 4) == "RIFF") { "WAV invalide" }
        var offset = 12
        var channels = 1
        var sampleRate = 0
        var bits = 0
        var dataOffset = -1
        var dataSize = 0
        while (offset + 8 <= bytes.size) {
            val id = String(bytes, offset, 4)
            val size = ByteBuffer.wrap(bytes, offset + 4, 4)
                .order(ByteOrder.LITTLE_ENDIAN)
                .int
            val body = offset + 8
            when (id) {
                "fmt " -> {
                    channels = ByteBuffer.wrap(bytes, body + 2, 2)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .short.toInt()
                    sampleRate = ByteBuffer.wrap(bytes, body + 4, 4)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .int
                    bits = ByteBuffer.wrap(bytes, body + 14, 2)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .short.toInt()
                }
                "data" -> {
                    dataOffset = body
                    dataSize = size
                    break
                }
            }
            offset = body + size + (size and 1)
        }
        require(channels == 1 && bits == 16 && sampleRate > 0 && dataOffset >= 0) {
            "Format WAV non pris en charge"
        }
        val end = (dataOffset + dataSize).coerceAtMost(bytes.size)
        val samples = FloatArray((end - dataOffset) / 2)
        var index = dataOffset
        var sample = 0
        while (index + 1 < end) {
            val value = ((bytes[index].toInt() and 0xff) or (bytes[index + 1].toInt() shl 8)).toShort()
            samples[sample++] = value / 32_768.0f
            index += 2
        }
        return SpeechAudio(samples = samples, sampleRate = sampleRate)
    }

    private companion object {
        private const val TAG = "MwalimuVoiceTest"
    }
}
