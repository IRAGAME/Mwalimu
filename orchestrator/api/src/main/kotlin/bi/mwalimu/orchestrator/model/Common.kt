package bi.mwalimu.orchestrator.model

@JvmInline
value class LanguageCode(val bcp47: String) {
    init { require(bcp47.isNotBlank()) { "LanguageCode must not be blank" } }

    companion object {
        val FRENCH = LanguageCode("fr")
        val KIRUNDI = LanguageCode("rn")
        val ENGLISH = LanguageCode("en")
    }
}

@JvmInline
value class GradeLevel(val value: String) {
    init { require(value.isNotBlank()) { "GradeLevel must not be blank" } }
}

enum class DifficultyLevel {
    SUPPORTED,
    STANDARD,
    CHALLENGE,
}

enum class ResourceType {
    TEXT,
    IMAGE,
    AUDIO,
    VIDEO,
    DOCUMENT,
    TABLE,
    EXERCISE,
    OTHER,
}

enum class SourceType {
    OFFICIAL_CURRICULUM,
    TEACHER_AUTHORED,
    IMPORTED,
    RECONSTRUCTED,
    UNKNOWN,
}

data class Provenance(
    val sourceType: SourceType,
    val sourceId: String? = null,
    val locator: String? = null,
    val version: String? = null,
) {
    val isOfficial: Boolean
        get() = sourceType == SourceType.OFFICIAL_CURRICULUM
}

enum class ValidationStatus {
    VALIDATED,
    IN_REVIEW,
    RECONSTRUCTED,
    UNVERIFIED,
}

enum class InputType {
    TEXT,
    VOICE_TRANSCRIPT,
    EXERCISE_ANSWER,
    NAVIGATION,
    BOARD_ACTION,
}

enum class IntentType {
    ASK_QUESTION,
    EXPLAIN_CONCEPT,
    START_LESSON,
    CONTINUE_LESSON,
    REPEAT_EXPLANATION,
    SIMPLIFY_EXPLANATION,
    GIVE_EXAMPLE,
    START_EXERCISE,
    SUBMIT_ANSWER,
    REQUEST_HINT,
    REQUEST_CORRECTION,
    REQUEST_SUMMARY,
    NAVIGATE_LESSON,
    GENERAL_CONVERSATION,
    UNKNOWN,
}

enum class IntentSource {
    RULE,
    MODEL,
    FALLBACK,
}

enum class PedagogicalStrategy {
    EXPLAIN,
    DEMONSTRATE,
    ASK,
    HINT,
    PRACTICE,
    CORRECT,
    SIMPLIFY,
    REINFORCE,
    REMEDIATE,
    SUMMARIZE,
}

enum class ExpectedInput {
    TEXT,
    ANSWER,
    CHOICE,
    CONFIRMATION,
    NONE,
}

enum class ConversationRole {
    STUDENT,
    TUTOR,
    SYSTEM,
}

enum class ExplanationPace {
    SLOW,
    NORMAL,
    FAST,
}

enum class SessionStatus {
    ACTIVE,
    PAUSED,
    COMPLETED,
    CLOSED,
}

enum class LessonStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED,
}

enum class LessonActivityType {
    EXPLANATION,
    EXAMPLE,
    GUIDED_PRACTICE,
    EXERCISE,
    SUMMARY,
    ASSESSMENT,
}

enum class CompletionRule {
    VIEWED,
    ANSWERED,
    CORRECT_OR_MAX_ATTEMPTS,
    COMPLETED,
}

enum class ExerciseType {
    MULTIPLE_CHOICE,
    TRUE_FALSE,
    SHORT_ANSWER,
    NUMERIC,
    OPEN_RESPONSE,
}

enum class ExerciseNextAction {
    RETRY,
    SHOW_HINT,
    SHOW_CORRECTION,
    NEXT_ACTIVITY,
    COMPLETE_LESSON,
    ASK_CLARIFICATION,
    MANUAL_REVIEW,
}

enum class BoardActionType {
    SHOW_TEXT,
    WRITE_TEXT,
    WRITE_LETTER,
    WRITE_SYLLABLE,
    SHOW_IMAGE,
    HIGHLIGHT,
    UNDERLINE,
    DRAW_LINE,
    CLEAR_BOARD,
    SHOW_STEP,
    REVEAL_ANSWER,
    PLAY_AUDIO,
    WAIT_FOR_STUDENT,
}

enum class BoardActionSource {
    LESSON_CONTENT,
    MODEL,
    SYSTEM,
}

enum class BoardTextStyle {
    TITLE,
    BODY,
    ACCENT,
    MONOSPACE,
    HANDWRITING,
}

enum class FinishReason {
    STOP,
    LENGTH,
    CANCELLED,
    ERROR,
    UNKNOWN,
}

enum class DraftConfidence {
    LOW,
    MEDIUM,
    HIGH,
}

enum class ValidationStage {
    STRUCTURE,
    SAFETY,
    LANGUAGE,
    EVIDENCE,
    PEDAGOGY,
}

enum class ValidationSeverity {
    INFO,
    WARNING,
    ERROR,
    CRITICAL,
}

enum class ValidationAction {
    ACCEPT,
    RETRY_WITH_CONSTRAINTS,
    FALLBACK_TO_SOURCE,
    ASK_CLARIFICATION,
    REJECT,
}

enum class PromptRole {
    SYSTEM,
    USER,
    ASSISTANT,
}

sealed interface ResponseFormat {
    data object Text : ResponseFormat
    data class Json(val schemaId: String? = null) : ResponseFormat
}
