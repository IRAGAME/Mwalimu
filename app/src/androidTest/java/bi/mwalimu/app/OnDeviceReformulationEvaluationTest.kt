package bi.mwalimu.app

import android.app.ActivityManager
import android.content.Context
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import bi.mwalimu.ai.android.OnDeviceAiEngine
import bi.mwalimu.ai.android.OnDeviceModelSelector
import bi.mwalimu.ai.android.OnDeviceModelSpec
import bi.mwalimu.orchestrator.core.prompt.VersionedPromptBuilder
import bi.mwalimu.orchestrator.core.validation.JsonTutorDraftParser
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.ActivityId
import bi.mwalimu.orchestrator.model.Competency
import bi.mwalimu.orchestrator.model.CompetencyId
import bi.mwalimu.orchestrator.model.ContextBudget
import bi.mwalimu.orchestrator.model.DifficultyLevel
import bi.mwalimu.orchestrator.model.EvidenceBundle
import bi.mwalimu.orchestrator.model.EvidencePassage
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.ExplanationPace
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.InputId
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.orchestrator.model.IntentResult
import bi.mwalimu.orchestrator.model.IntentSource
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.LearnerPreferences
import bi.mwalimu.orchestrator.model.LearnerProfile
import bi.mwalimu.orchestrator.model.LearningObjective
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.Lesson
import bi.mwalimu.orchestrator.model.LessonId
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.NormalizedInput
import bi.mwalimu.orchestrator.model.ObjectiveId
import bi.mwalimu.orchestrator.model.PassageId
import bi.mwalimu.orchestrator.model.PedagogicalConstraints
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.Provenance
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.ResourceId
import bi.mwalimu.orchestrator.model.SessionContext
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.SourceType
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.model.TurnContext
import bi.mwalimu.orchestrator.model.ValidationStatus
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Banc de reformulation ancrée, distinct du banc de questions ouvertes.
 *
 * Le rôle du moteur IA n'est pas de répondre de mémoire : il doit reformuler et
 * expliquer une notion déjà fournie par l'Education Core via l'Orchestrateur.
 * Ce test utilise donc le vrai [VersionedPromptBuilder] et de vrais extraits de
 * `BI-G6-FRA-001` : le modèle doit rester dans les preuves, sans ajouter de
 * pays, de chiffres ou de faits absents.
 *
 * ```bash
 * adb shell am instrument -w -r \
 *   -e runReformulationEvaluation true \
 *   -e modelId 'qwen2.5-0.5b-instruct-q4_k_m' \
 *   -e class 'bi.mwalimu.app.OnDeviceReformulationEvaluationTest#evaluatesSourceGroundedReformulation' \
 *   bi.mwalimu.app.test/androidx.test.runner.AndroidJUnitRunner
 * ```
 */
@RunWith(AndroidJUnit4::class)
class OnDeviceReformulationEvaluationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val targetContext = instrumentation.targetContext

    @Test
    fun evaluatesSourceGroundedReformulation() = runBlocking {
        assumeTrue(
            "Activer explicitement avec -e runReformulationEvaluation true",
            InstrumentationRegistry.getArguments()
                .getString("runReformulationEvaluation") == "true",
        )

        val spec = selectModel()
        Log.i(
            TAG,
            "model=${spec.id} task=source-grounded-reformulation prompts=${SCENARIOS.size}",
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
            SCENARIOS.forEachIndexed { index, scenario ->
                val promptResult = VersionedPromptBuilder().build(
                    context = turnContext(scenario.question),
                    evidence = evidenceBundle(scenario),
                    decision = decision(),
                )
                if (promptResult is OrchestratorResult.Failure) {
                    Log.e(
                        TAG,
                        "model=${spec.id} prompt=$index promptBuild=FAIL " +
                            "code=${promptResult.error.code} debug=${promptResult.error.debugMessage}",
                    )
                    return@forEachIndexed
                }
                val prompt = (promptResult as OrchestratorResult.Success).value
                Log.i(
                    TAG,
                    "model=${spec.id} prompt=$index question=${scenario.question} " +
                        "estimatedInputTokens=${prompt.estimatedInputTokens}",
                )

                val result = engine.generate(
                    GenerationRequest(
                        requestId = RequestId("reform-$index"),
                        prompt = prompt,
                        locale = LanguageCode.FRENCH,
                    ),
                )
                when (result) {
                    is OrchestratorResult.Failure -> Log.e(
                        TAG,
                        "model=${spec.id} prompt=$index generation=FAIL " +
                            "code=${result.error.code} debug=${result.error.debugMessage}",
                    )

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
                "model=${spec.id} validDrafts=$validDrafts/${SCENARIOS.size}",
            )
            assertTrue("Aucune reformulation valide n'a abouti.", validDrafts > 0)
        } finally {
            engine.close()
        }
    }

    private fun selectModel(): OnDeviceModelSpec {
        val activityManager =
            targetContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val candidates = OnDeviceModelSelector.candidates(
            availableAssetNames = targetContext.assets.list("models")?.toSet().orEmpty(),
            totalRamBytes = memoryInfo.totalMem,
            isLowRamDevice = activityManager.isLowRamDevice,
        )
        val requestedModelId = InstrumentationRegistry.getArguments().getString("modelId")
        return if (requestedModelId == null) {
            candidates.first()
        } else {
            candidates.firstOrNull { candidate -> candidate.id == requestedModelId }
                ?: error(
                    "Modèle demandé introuvable : $requestedModelId " +
                        "(disponibles : ${candidates.joinToString { it.id }}).",
                )
        }
    }

    private fun turnContext(question: String): TurnContext {
        val now = Instant.parse("2026-11-07T10:00:00Z")
        val studentId = StudentId("eval-student")
        val sessionId = SessionId("eval-session")
        val moduleId = ModuleId("BI-G6-FRA-001")
        val lessonId = LessonId("FRA-G6-001")
        val objectiveId = ObjectiveId("FRA-G6-001-OBJ-01")
        val competencyId = CompetencyId("FRA-G6-C1")
        val resourceId = ResourceId("RES-FRA-G6-001-FICHE")
        val provenance = Provenance(
            sourceType = SourceType.RECONSTRUCTED,
            sourceId = "BI-G6-FRA-001",
            locator = "Fiche pédagogique, texte",
            version = "1.0",
        )
        val objective = LearningObjective(
            objectiveId = objectiveId,
            description = "Comprendre un texte explicatif et en reformuler les idées.",
            competencyId = competencyId,
        )
        val competency = Competency(
            competencyId = competencyId,
            label = "Lire et comprendre un texte explicatif",
            description = "Reformuler avec ses propres mots les idées d'un texte.",
        )
        val lesson = Lesson(
            lessonId = lessonId,
            moduleId = moduleId,
            title = "Le lac Tanganyika, un trésor à protéger",
            language = LanguageCode.FRENCH,
            grade = GradeLevel("G6"),
            objectives = listOf(objective),
            competencies = listOf(competency),
            resourceIds = listOf(resourceId),
            summary = "Le lac Tanganyika est un patrimoine commun menacé par la pollution, " +
                "la déforestation et la surpêche ; des solutions existent.",
            validationStatus = ValidationStatus.RECONSTRUCTED,
            provenance = provenance,
            version = "1.0",
        )
        val profile = LearnerProfile(
            studentId = studentId,
            grade = GradeLevel("G6"),
            preferredLanguage = LanguageCode.FRENCH,
            preferences = LearnerPreferences(
                explanationPace = ExplanationPace.NORMAL,
                prefersExamples = true,
                audioEnabled = false,
            ),
            updatedAt = now,
        )
        val session = SessionContext(
            sessionId = sessionId,
            studentId = studentId,
            status = SessionStatus.ACTIVE,
            language = LanguageCode.FRENCH,
            currentModuleId = moduleId,
            currentLessonId = lessonId,
            currentActivityId = ActivityId("FRA-G6-001-A1"),
            currentExerciseId = null,
            currentObjectiveId = objectiveId,
            learningState = LearningState(targetObjectiveId = objectiveId),
        )
        return TurnContext(
            normalizedInput = NormalizedInput(
                inputId = InputId("eval-input"),
                studentId = studentId,
                sessionId = sessionId,
                type = InputType.TEXT,
                originalContent = question,
                normalizedContent = question,
                language = LanguageCode.FRENCH,
            ),
            intent = IntentResult(
                intent = IntentType.EXPLAIN_CONCEPT,
                confidence = 0.95f,
                source = IntentSource.RULE,
            ),
            learnerProfile = profile,
            session = session,
            recentConversation = emptyList(),
            conversationSummary = null,
            lesson = lesson,
            budget = ContextBudget(
                maxInputTokens = 2_048,
                maxHistoryTurns = 0,
                maxEvidenceCharacters = 3_000,
                reservedOutputTokens = 384,
            ),
        )
    }

    private fun evidenceBundle(scenario: Scenario): EvidenceBundle {
        val passage = EvidencePassage(
            passageId = PassageId("P1"),
            resourceId = ResourceId("RES-FRA-G6-001-FICHE"),
            lessonId = LessonId("FRA-G6-001"),
            title = "Le lac Tanganyika, un trésor à protéger",
            text = scenario.source,
            language = LanguageCode.FRENCH,
            validationStatus = ValidationStatus.RECONSTRUCTED,
            locator = "Fiche pédagogique, texte",
            score = 1.0,
            provenance = Provenance(
                sourceType = SourceType.RECONSTRUCTED,
                sourceId = "BI-G6-FRA-001",
                locator = "Fiche pédagogique, texte",
                version = "1.0",
            ),
        )
        return EvidenceBundle(
            query = scenario.question,
            passages = listOf(passage),
            coreVersion = "eval",
            candidatesCount = 1,
        )
    }

    private fun decision(): PedagogicalDecision = PedagogicalDecision(
        strategy = PedagogicalStrategy.EXPLAIN,
        reasonCode = "EVAL_SOURCE_GROUNDED_REFORMULATION",
        difficulty = DifficultyLevel.STANDARD,
        constraints = PedagogicalConstraints(
            maxSentences = 3,
            maxWords = 60,
            includeExample = false,
            requireCitation = true,
            askFollowUp = false,
            simplifyVocabulary = true,
            revealFullSolution = false,
        ),
        nextExpectedInput = ExpectedInput.TEXT,
    )

    private fun OrchestratorResult<*>.describe(): String = when (this) {
        is OrchestratorResult.Success -> "success"
        is OrchestratorResult.Failure -> "${error.code}: ${error.debugMessage}"
    }

    private data class Scenario(
        val question: String,
        val source: String,
    )

    private companion object {
        const val TAG = "MwalimuReformEval"

        val SCENARIOS = listOf(
            Scenario(
                question = "Je n'ai pas compris : « Le lac Tanganyika est partagé par " +
                    "quatre pays ». Explique-moi avec tes mots et nomme ces quatre pays.",
                source = "Le lac Tanganyika s’étend le long de la frontière ouest du " +
                    "Burundi. Il est partagé par quatre pays : le Burundi, la République " +
                    "démocratique du Congo, la Tanzanie et la Zambie. C’est l’un des lacs " +
                    "les plus profonds du monde. Ses eaux abritent des centaines d’espèces " +
                    "de poissons, dont beaucoup ne vivent nulle part ailleurs.",
            ),
            Scenario(
                question = "Explique pourquoi le lac Tanganyika est important pour les " +
                    "habitants de la région.",
                source = "Pour les habitants de la région, le lac est une source de vie. " +
                    "Les pêcheurs y trouvent du poisson, comme le ndagala ou le mukeke. " +
                    "Les agriculteurs utilisent l’eau pour irriguer leurs champs. Le lac " +
                    "permet aussi de transporter des marchandises et de développer le " +
                    "tourisme.",
            ),
            Scenario(
                question = "Quelles menaces pèsent sur le lac ? Explique-les simplement, " +
                    "y compris le mot « érosion ».",
                source = "Malheureusement, le lac est menacé. Les déchets plastiques, les " +
                    "eaux usées et les produits chimiques utilisés dans les champs " +
                    "finissent souvent dans ses eaux. La déforestation des collines " +
                    "provoque l’érosion : la terre descend dans le lac et trouble l’eau. " +
                    "La surpêche réduit le nombre de poissons. Certaines espèces sont " +
                    "aujourd’hui en danger.",
            ),
            Scenario(
                question = "Que peut faire un élève comme moi pour protéger le lac ?",
                source = "Pourtant, des solutions existent. Les autorités et les " +
                    "associations sensibilisent les habitants au tri des déchets. Les " +
                    "pêcheurs respectent des périodes de repos pour laisser les poissons " +
                    "se reproduire. Les écoles organisent des journées de nettoyage des " +
                    "rives. Chacun peut agir à son niveau : éviter de jeter des déchets " +
                    "dans l’eau, économiser l’eau et protéger les arbres.",
            ),
        )
    }
}
