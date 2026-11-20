package bi.mwalimu.orchestrator.model

import java.time.Instant

data class SessionSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val sessionId: SessionId,
    val studentId: StudentId,
    val status: SessionStatus,
    val language: LanguageCode,
    val grade: GradeLevel,
    val currentModuleId: ModuleId? = null,
    val currentLessonId: LessonId? = null,
    val currentActivityId: ActivityId? = null,
    val currentExerciseId: ExerciseId? = null,
    val lessonProgress: LessonProgress? = null,
    val learningState: LearningState = LearningState(),
    val conversationSummary: ConversationSummary? = null,
    val recentTurns: List<ConversationTurn> = emptyList(),
    val lastBoardActions: List<BoardAction> = emptyList(),
    val createdAt: Instant,
    val updatedAt: Instant,
    val lastInteractionAt: Instant,
) {
    val isRecoverable: Boolean
        get() = status == SessionStatus.ACTIVE || status == SessionStatus.PAUSED

    companion object {
        /**
         * Version du format de session persisté.
         *
         * Toute évolution incompatible du snapshot doit incrémenter cette
         * valeur et fournir une migration explicite dans l'adaptateur.
         */
        const val CURRENT_SCHEMA_VERSION: Int = 1
    }
}
