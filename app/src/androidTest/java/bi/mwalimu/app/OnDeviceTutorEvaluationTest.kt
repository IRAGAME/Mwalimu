package bi.mwalimu.app

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import bi.mwalimu.ai.android.OnDeviceAiEngine
import bi.mwalimu.ai.android.OnDeviceModelSelector
import bi.mwalimu.orchestrator.core.validation.JsonTutorDraftParser
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.PromptBundle
import bi.mwalimu.orchestrator.model.PromptMessage
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.ResponseFormat
import bi.mwalimu.orchestrator.model.TutorDraftContract
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Banc d'évaluation manuel du modèle réellement sélectionné (Qwen ou Bonsai).
 *
 * Il n'est pas exécuté par `connectedDebugAndroidTest` par défaut :
 *
 * ```bash
 * adb shell am instrument -w -r \
 *   -e runModelEvaluation true \
 *   -e modelId 'qwen2.5-0.5b-instruct-q4_k_m' \
 *   -e class 'bi.mwalimu.app.OnDeviceTutorEvaluationTest#evaluatesSelectedModelOnFrenchPrompts' \
 *   bi.mwalimu.app.test/androidx.test.runner.AndroidJUnitRunner
 * ```
 *
 * `modelId` est facultatif : sans lui, le banc utilise le modèle
 * automatiquement préféré. Avec lui, il mesure exactement le modèle demandé,
 * sans bascule silencieuse, pour comparer Qwen 0.5B et Bonsai 2 2B.
 *
 * Les logs `MwalimuModelEval` contiennent le modèle, la latence, les tokens et
 * la sortie brute.
 */
@RunWith(AndroidJUnit4::class)
class OnDeviceTutorEvaluationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext

    @Test
    fun evaluatesSelectedModelOnFrenchPrompts() = runBlocking {
        assumeTrue(
            "Activer explicitement avec -e runModelEvaluation true",
            InstrumentationRegistry.getArguments().getString("runModelEvaluation") == "true",
        )

        val activityManager =
            targetContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val candidates = OnDeviceModelSelector.candidates(
            availableAssetNames = targetContext.assets.list("models")?.toSet().orEmpty(),
            totalRamBytes = memoryInfo.totalMem,
            isLowRamDevice = activityManager.isLowRamDevice,
        )
        val requestedModelId = InstrumentationRegistry.getArguments().getString("modelId")
        val spec = if (requestedModelId == null) {
            candidates.first()
        } else {
            candidates.firstOrNull { candidate -> candidate.id == requestedModelId }
                ?: error(
                    "Modèle demandé introuvable : $requestedModelId " +
                        "(disponibles : ${candidates.joinToString { it.id }}).",
                )
        }
        Log.i(
            TAG,
            "requestedModel=${requestedModelId ?: "auto"} selectedModel=${spec.id} " +
                "candidates=${candidates.joinToString { candidate -> candidate.id }}",
        )
        val engine = OnDeviceAiEngine(targetContext, spec)
        val parser = JsonTutorDraftParser()
        try {
            val prepared = engine.prepare()
            assertTrue(
                "Préparation impossible pour ${spec.id}: ${prepared.describe()}",
                prepared is OrchestratorResult.Success,
            )

            var validDrafts = 0
            PROMPTS.forEachIndexed { index, prompt ->
                val result = engine.generate(prompt.copy(requestId = RequestId("eval-$index")))
                when (result) {
                    is OrchestratorResult.Failure -> {
                        Log.e(
                            TAG,
                            "model=${spec.id} prompt=$index generation=FAIL " +
                                "code=${result.error.code} debug=${result.error.debugMessage}",
                        )
                    }

                    is OrchestratorResult.Success -> {
                        val response = result.value
                        val parsed = parser.parse(response.rawText)
                        val valid = parsed is OrchestratorResult.Success
                        if (valid) validDrafts++
                        Log.i(
                            TAG,
                            "model=${spec.id} prompt=$index latencyMs=${response.latencyMs} " +
                                "inputTokens=${response.usage.inputTokens} " +
                                "outputTokens=${response.usage.outputTokens} " +
                                "finish=${response.finishReason} jsonValid=$valid",
                        )
                        Log.i(TAG, "model=${spec.id} prompt=$index raw=${response.rawText}")
                    }
                }
            }
            Log.i(
                TAG,
                "model=${spec.id} validDrafts=$validDrafts/${PROMPTS.size}",
            )
            assertTrue("Aucune génération n'a abouti.", validDrafts > 0)
        } finally {
            engine.close()
        }
    }

    private fun OrchestratorResult<*>.describe(): String = when (this) {
        is OrchestratorResult.Success -> "success"
        is OrchestratorResult.Failure -> "${error.code}: ${error.debugMessage}"
    }

    private companion object {
        const val TAG = "MwalimuModelEval"

        val PROMPTS = listOf(
            request(
                question = "Explique en mots simples ce qu'est un lac.",
                evidence = true,
            ),
            request(
                question = "Pourquoi le lac Tanganyika est-il important pour les pays qui l'entourent ?",
                evidence = true,
            ),
            request(
                question = "Je n'ai pas compris la différence entre un lac et une rivière.",
                evidence = false,
            ),
            request(
                question = "Donne-moi un exemple de phrase avec le mot « préserver ».",
                evidence = false,
            ),
        )

        fun request(question: String, evidence: Boolean): GenerationRequest {
            val evidenceBlock = if (evidence) {
                """
                    PREUVES
                    [P1] resource=RES-FRA-G6-001-FICHE passage=P1
                    Titre : Le lac Tanganyika, un trésor à protéger
                    Extrait : Le lac Tanganyika est un immense lac d'eau douce
                    partagé par plusieurs pays. Sa biodiversité est menacée par
                    la pollution et la surpêche.
                """.trimIndent()
            } else {
                "Aucune preuve n'est disponible pour cette question."
            }
            return GenerationRequest(
                requestId = RequestId("eval"),
                prompt = PromptBundle(
                    system = "Tu es MWALIMU, un tuteur de français pour un élève de 6e. " +
                        "Explique avec des phrases courtes et bienveillantes. " +
                        TutorDraftContract.promptInstruction,
                    messages = listOf(
                        PromptMessage(PromptRole.SYSTEM, evidenceBlock),
                        PromptMessage(PromptRole.USER, question),
                    ),
                    responseFormat = ResponseFormat.Json(TutorDraftContract.SCHEMA_ID),
                    templateId = "model-evaluation",
                    templateVersion = "1",
                ),
                locale = LanguageCode.FRENCH,
            )
        }
    }
}
