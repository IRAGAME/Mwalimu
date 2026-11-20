package bi.mwalimu.education.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class LifecycleStatus {
    DRAFT,
    REVIEW,
    VALIDATED,
    PUBLISHED,
    ARCHIVED,
}

@Serializable
enum class ValidationState {
    PASS,
    FAIL,
    WARN,
    PENDING,
    NOT_RUN,
    NOT_APPLICABLE,
}

@Serializable
enum class SourceType {
    OFFICIAL,
    RECONSTRUCTED,
    IMPORTED,
    TECHNICAL_FIXTURE,
}

@Serializable
enum class Availability {
    AVAILABLE,
    MISSING,
    PLANNED,
}

@Serializable
enum class ResourceAvailability {
    AVAILABLE,
    MISSING,
}

@Serializable
enum class AssessmentAvailability {
    AVAILABLE,
    PLANNED,
}

@Serializable
enum class PedagogicalStage {
    DISCOVERY,
    PRACTICE,
    CONSOLIDATION,
    ASSESSMENT,
}

@Serializable
enum class ContentBlockType {
    TEACHER_NOTE,
    INSTRUCTION,
    TRANSITION,
    EXAMPLE,
    NOTE,
    RESOURCE_CAPTION,
    LETTER,
    SYLLABLE,
    WORD,
    SENTENCE,
}

@Serializable
enum class BoardActionType {
    SHOW_TEXT,
    SHOW_LETTER,
    SHOW_SYLLABLE,
    SHOW_WORD,
    SHOW_IMAGE,
    PLAY_AUDIO,
    WRITE_TEXT,
    HIGHLIGHT,
    DRAW_LINE,
    SHOW_CHOICES,
    SHOW_WRITING_STROKES,
    CLEAR_BOARD,
}

@Serializable
enum class ResourceType {
    IMAGE,
    AUDIO,
    VIDEO,
    DOCUMENT,
    TEXT,
    ANIMATION,
}

@Serializable
enum class ResourceStatus {
    MISSING,
    PLACEHOLDER,
    DRAFT,
    REVIEW,
    VALIDATED,
    PUBLISHED,
    ARCHIVED,
}

@Serializable
enum class ResourceSourceType {
    OFFICIAL,
    NATIVE_RECORDING,
    TO_RECORD,
    TO_PROVIDE,
    TTS_DEMO,
    GENERATED_PLACEHOLDER,
    IMPORTED,
}

@Serializable
enum class ExerciseType {
    MULTIPLE_CHOICE,
    IMAGE_SELECTION,
    AUDIO_IDENTIFICATION,
    TEXT_INPUT,
    LETTER_MATCHING,
    SYLLABLE_ASSEMBLY,
    ORDERING,
    HANDWRITING,
    ORAL_RESPONSE,
}

@Serializable
enum class AnswerMode {
    DETERMINISTIC,
    HUMAN_REVIEW,
    AI_ENGINE_ASSISTED,
    NOT_EVALUABLE,
}

@Serializable
enum class AssessmentType {
    FORMATIVE,
    DIAGNOSTIC,
    SUMMATIVE,
}

@Serializable
enum class ReferenceType {
    CURRICULUM,
    TEXTBOOK,
    TEACHER_GUIDE,
    ORAL_SOURCE,
    RESEARCH,
    OTHER,
}

@Serializable
enum class AuthorRole {
    AUTHOR,
    REVIEWER,
    PEDAGOGICAL_REVIEWER,
    LINGUISTIC_REVIEWER,
    TECHNICAL_REVIEWER,
    EDITOR,
}

@Serializable
enum class ProgressStatus {
    NOT_STARTED,
    IN_PROGRESS,
    COMPLETED,
}

@Serializable
enum class SourceRelationship {
    DIRECT_EXTRACTION,
    CONTENT_REFERENCE,
    ADAPTATION,
    PEDAGOGICAL_INSPIRATION,
    CROSS_REFERENCE,
}

@Serializable
enum class SourceValidationStatus {
    PENDING,
    VERIFIED,
    REJECTED,
}

@Serializable
enum class SourceTransformationMethod {
    NONE,
    RULE_BASED,
    DOCUMENT_STRUCTURE,
    OCR,
    AI_ASSISTED,
    HUMAN_ASSISTED,
}

@Serializable
enum class SourceContentType {
    LESSON,
    EXERCISE,
    ASSESSMENT,
    COMPETENCY,
    OBJECTIVE,
    PREREQUISITE,
    ACTIVITY,
    RESOURCE,
    EXTRACTION_PROPOSAL,
}

@Serializable
enum class CopyrightStatus {
    UNKNOWN,
    PUBLIC_DOMAIN,
    COPYRIGHTED,
    OPEN_LICENSE,
    OTHER,
}

@Serializable
enum class ValidationSubjectType {
    CONTENT_ITEM,
    DOCUMENT,
    SOURCE_REFERENCE,
    EXTRACTION_PROPOSAL,
    RESOURCE,
}

@Serializable
enum class ValidationDimensionName {
    TECHNICAL,
    DOCUMENT_AUTHENTICITY,
    OFFICIAL_SOURCE,
    PEDAGOGICAL,
    LINGUISTIC,
    SOURCE_TRACEABILITY,
    RESOURCE_QUALITY,
    RIGHTS,
}

@Serializable
enum class ValidationRecordStatus {
    PENDING,
    APPROVED,
    REJECTED,
    REVOKED,
}
