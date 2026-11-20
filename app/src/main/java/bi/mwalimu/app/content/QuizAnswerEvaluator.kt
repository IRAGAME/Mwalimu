package bi.mwalimu.app.content

import bi.mwalimu.orchestrator.core.pedagogy.DeterministicExerciseEvaluator
import bi.mwalimu.orchestrator.model.AnswerEvaluation
import bi.mwalimu.orchestrator.model.ExerciseOption
import java.time.Instant

/**
 * Branche les écrans de quiz sur le correcteur déterministe de l'Orchestrateur.
 *
 * Aucune réponse n'est corrigée par le modèle de langage. Les questions issues
 * d'Education Core conservent leurs vrais identifiants de choix ; les questions
 * de démonstration utilisent des identifiants synthétiques stables (`A`, `B`…).
 */
class QuizAnswerEvaluator(
    private val evaluator: DeterministicExerciseEvaluator = DeterministicExerciseEvaluator(),
) {
    fun evaluate(
        question: DemoQuestion,
        selectedIndex: Int,
        evaluatedAt: Instant = Instant.now(),
    ): AnswerEvaluation {
        val choiceIds = question.resolvedChoiceIds()
        val correctChoiceId = question.choiceIdAt(question.correctIndex)
            ?: return evaluator.evaluateChoice(
                answer = "",
                options = emptyList(),
                correctOptionIds = emptySet(),
                evaluatedAt = evaluatedAt,
            )
        val selectedChoiceId = question.choiceIdAt(selectedIndex)
            ?: return evaluator.evaluateChoice(
                answer = "",
                options = emptyList(),
                correctOptionIds = setOf(correctChoiceId),
                evaluatedAt = evaluatedAt,
            )
        val options = question.options.mapIndexed { index, label ->
            ExerciseOption(
                optionId = choiceIds[index],
                text = label,
            )
        }
        return evaluator.evaluateChoice(
            answer = selectedChoiceId,
            options = options,
            correctOptionIds = setOf(correctChoiceId),
            evaluatedAt = evaluatedAt,
        )
    }
}
