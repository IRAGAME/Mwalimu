package bi.mwalimu.orchestrator.core.intent

import bi.mwalimu.orchestrator.core.common.TextNormalizer
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.IntentCandidate
import bi.mwalimu.orchestrator.model.IntentResult
import bi.mwalimu.orchestrator.model.IntentSource
import bi.mwalimu.orchestrator.model.IntentType
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.orchestrator.model.NormalizedInput
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.SessionSnapshot

interface IntentManager {
    suspend fun detect(
        input: NormalizedInput,
        session: SessionSnapshot,
    ): OrchestratorResult<IntentResult>
}

/**
 * Classification déterministe par règles.
 *
 * Le LLM n'intervient pas ici. La configuration `allowLlmIntentFallback` est
 * réservée à une extension future, désactivée par défaut.
 */
class DeterministicIntentManager(
    private val config: OrchestratorConfig = OrchestratorConfig(),
) : IntentManager {

    override suspend fun detect(
        input: NormalizedInput,
        session: SessionSnapshot,
    ): OrchestratorResult<IntentResult> {
        val text = TextNormalizer.forMatching(input.normalizedContent)
        val hasExercise = session.currentExerciseId != null
        val question = isQuestion(input.normalizedContent, text)

        val detected = when {
            input.type == InputType.EXERCISE_ANSWER ->
                result(IntentType.SUBMIT_ANSWER, 0.98f, "explicit_exercise_answer")

            hasAny(text, "repete", "repeter", "recommence", "recommencer") ->
                result(IntentType.REPEAT_EXPLANATION, 0.96f, "explicit_repeat")

            hasAny(
                text,
                "plus simple",
                "simplifie",
                "simplifier",
                "je ne comprends pas",
                "je comprends pas",
                "trop difficile",
            ) ->
                result(IntentType.SIMPLIFY_EXPLANATION, 0.94f, "explicit_simplify")

            hasAny(text, "indice", "aide", "aidez moi", "hint") ->
                result(IntentType.REQUEST_HINT, 0.93f, "explicit_hint")

            hasAny(text, "corrige", "correction", "verifie ma reponse", "verifie") ->
                result(IntentType.REQUEST_CORRECTION, 0.92f, "explicit_correction")

            hasAny(text, "resume", "resumer", "summary") ->
                result(IntentType.REQUEST_SUMMARY, 0.91f, "explicit_summary")

            hasAny(text, "exemple", "donne moi un exemple", "montre moi") ->
                result(IntentType.GIVE_EXAMPLE, 0.90f, "explicit_example")

            hasAny(text, "suivant", "precedent", "next", "previous", "change de lecon", "va au chapitre") ->
                result(IntentType.NAVIGATE_LESSON, 0.90f, "explicit_navigation")

            hasAny(text, "quiz", "exercice", "entrainement", "entraine toi") ->
                result(IntentType.START_EXERCISE, 0.90f, "explicit_exercise")

            startsLesson(text) ->
                result(IntentType.START_LESSON, 0.90f, "explicit_start_lesson")

            hasAny(text, "continue", "poursuis", "poursuivre") ->
                result(IntentType.CONTINUE_LESSON, 0.90f, "explicit_continue")

            hasAny(text, "bonjour", "salut", "merci", "au revoir", "hello") ->
                result(IntentType.GENERAL_CONVERSATION, 0.86f, "greeting")

            question && hasAny(text, "explique", "expliquer", "definition", "c est quoi", "qu est ce que") ->
                result(IntentType.EXPLAIN_CONCEPT, 0.88f, "question_explain")

            question ->
                result(IntentType.ASK_QUESTION, 0.82f, "question_mark_or_word")

            hasAny(text, "explique", "expliquer", "definition") ->
                result(IntentType.EXPLAIN_CONCEPT, 0.86f, "explicit_explain")

            hasExercise && text.isNotBlank() ->
                result(IntentType.SUBMIT_ANSWER, 0.78f, "exercise_context")

            else -> result(
                intent = IntentType.UNKNOWN,
                confidence = 0.20f,
                reasonCode = "no_rule_match",
                clarificationNeeded = true,
                clarificationQuestion = CLARIFICATION_QUESTION,
            )
        }

        return OrchestratorResult.Success(normalized(detected))
    }

    private fun normalized(result: IntentResult): IntentResult {
        if (result.intent == IntentType.UNKNOWN) return result
        if (result.confidence >= config.intentConfidenceThreshold) return result
        return result.copy(
            intent = IntentType.UNKNOWN,
            confidence = 0.20f,
            source = IntentSource.RULE,
            clarificationNeeded = true,
            clarificationQuestion = CLARIFICATION_QUESTION,
        )
    }

    private fun result(
        intent: IntentType,
        confidence: Float,
        reasonCode: String,
        clarificationNeeded: Boolean = false,
        clarificationQuestion: String? = null,
    ): IntentResult = IntentResult(
        intent = intent,
        confidence = confidence,
        source = IntentSource.RULE,
        candidates = listOf(
            IntentCandidate(
                intent = intent,
                confidence = confidence,
                reasonCode = reasonCode,
            ),
        ),
        clarificationNeeded = clarificationNeeded,
        clarificationQuestion = clarificationQuestion,
    )

    private fun startsLesson(text: String): Boolean =
        (hasAny(text, "commence", "commence la", "demarre", "demarrer", "start") &&
            hasAny(text, "lecon", "cours", "lesson"))

    private fun isQuestion(original: String, matching: String): Boolean =
        original.trim().endsWith("?") ||
            hasAny(
                matching,
                "pourquoi",
                "comment",
                "qu est ce que",
                "c est quoi",
                "quelle",
                "quel",
                "combien",
                "est ce que",
                "peux tu",
            )

    private fun hasAny(text: String, vararg phrases: String): Boolean =
        phrases.any { phrase ->
            text == phrase ||
                text.startsWith("$phrase ") ||
                text.endsWith(" $phrase") ||
                text.contains(" $phrase ")
        }

    private companion object {
        const val CLARIFICATION_QUESTION =
            "Veux-tu que je répète, que je simplifie ou que je te propose un exercice ?"
    }
}
