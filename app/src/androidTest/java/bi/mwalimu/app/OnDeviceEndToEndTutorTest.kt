package bi.mwalimu.app

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.CreateSessionRequest
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.InputId
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.model.StudentInput
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Vérifie le chemin complet de production : Education Core → Orchestrateur →
 * moteur local Bonsai/Qwen → parseur → validateur, sans passer par l'UI.
 *
 * Ce test est volontairement opt-in car il charge le grand modèle et prend
 * plusieurs dizaines de secondes :
 *
 * ```bash
 * adb shell am instrument -w -r \
 *   -e runEndToEndTutor true \
 *   -e class 'bi.mwalimu.app.OnDeviceEndToEndTutorTest#answersFromInjectedEvidence' \
 *   bi.mwalimu.app.test/androidx.test.runner.AndroidJUnitRunner
 * ```
 */
@RunWith(AndroidJUnit4::class)
class OnDeviceEndToEndTutorTest {

    @Test
    fun answersFromInjectedEvidence() = runBlocking {
        assumeTrue(
            "Activer explicitement avec -e runEndToEndTutor true",
            InstrumentationRegistry.getArguments().getString("runEndToEndTutor") == "true",
        )

        val app = InstrumentationRegistry.getInstrumentation()
            .targetContext
            .applicationContext as MwalimuApp
        val orchestrator = app.container.orchestrator
        val studentId = StudentId("student-e2e-${UUID.randomUUID()}")

        val created = orchestrator.sessions.create(
            CreateSessionRequest(
                studentId = studentId,
                language = LanguageCode.FRENCH,
                grade = GradeLevel("G6"),
                moduleId = ModuleId("BI-G6-FRA-001"),
            ),
        )
        val session = when (created) {
            is OrchestratorResult.Success -> created.value
            is OrchestratorResult.Failure -> error(
                "Création de session impossible : ${created.error.code}",
            )
        }

        val result = orchestrator.conversation.process(
            StudentInput(
                inputId = InputId("input-e2e-${UUID.randomUUID()}"),
                studentId = studentId,
                sessionId = session.sessionId,
                type = InputType.TEXT,
                content = "Pourquoi le lac Tanganyika est-il menacé ?",
                language = LanguageCode.FRENCH,
                timestamp = Instant.now(),
                metadata = mapOf("source" to "android_end_to_end_test"),
            ),
        )

        val turn = when (result) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> error(
                "Tour du tuteur impossible : ${result.error.code} " +
                    "(${result.error.debugMessage})",
            )
        }

        Log.i("MwalimuE2E", "Réponse du tuteur : ${turn.assistantText}")
        assertTrue("La réponse du tuteur est vide.", turn.assistantText.isNotBlank())
        assertTrue(
            "La réponse doit citer au moins une preuve réellement injectée.",
            turn.citations.isNotEmpty(),
        )
        assertTrue(
            "Les citations doivent venir du texte de la leçon, pas d'un exercice.",
            turn.citations.none { citation ->
                citation.title == "Quel est le thème principal du texte ?"
            },
        )
        val normalizedAnswer = turn.assistantText.lowercase()
        assertFalse(
            "La réponse reprend un distracteur d'exercice : ${turn.assistantText}",
            normalizedAnswer.contains("panier") ||
                normalizedAnswer.contains("voyage touristique"),
        )
        val causeFamilies = listOf(
            listOf("déchet", "dechet", "eaux usées", "eaux usees", "chimique"),
            listOf("érosion", "erosion", "déforestation", "deforestation"),
            listOf("surpêche", "surpeche"),
        )
        val coveredFamilies = causeFamilies.count { family ->
            family.any { term -> normalizedAnswer.contains(term) }
        }
        assertTrue(
            "La réponse doit reprendre au moins deux familles de causes du texte : " +
                turn.assistantText,
            coveredFamilies >= 2,
        )
        assertFalse(
            "Le tour a utilisé le fallback source au lieu du modèle local : ${turn.warnings}",
            turn.warnings.any { warning ->
                warning.code == "FALLBACK_TO_SOURCE" || warning.code == "SOURCE_UNAVAILABLE"
            },
        )
    }
}
