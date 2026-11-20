package bi.mwalimu.orchestrator.core.pedagogy

/**
 * Étiquettes stables produites par la correction déterministe.
 *
 * Elles servent au contrôleur pédagogique et aux adaptateurs sans dépendre
 * d'une chaîne libre inventée par le modèle.
 */
object ExerciseEvaluationTags {
    const val EMPTY_ANSWER = "empty_answer"
    const val INCORRECT = "incorrect"
    const val INVALID_NUMBER = "invalid_number"
    const val UNKNOWN_OPTION = "unknown_option"
    const val MISSING_CHOICE = "missing_choice"
    const val WRONG_CHOICE = "wrong_choice"
    const val MANUAL_REVIEW_REQUIRED = "manual_review_required"
}
