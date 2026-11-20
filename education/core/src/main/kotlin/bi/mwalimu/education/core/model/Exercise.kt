package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ExerciseChoice(
    @SerialName("choice_id") val choiceId: ChoiceId,
    val label: String,
    @SerialName("resource_id") val resourceId: ResourceId? = null,
)

@Serializable
data class MatchingPair(
    val left: String,
    val right: String,
)

@Serializable
data class Exercise(
    @SerialName("exercise_id") val exerciseId: ExerciseId,
    val type: ExerciseType,
    val prompt: String,
    @SerialName("instruction_language") val instructionLanguage: LanguageTag,
    @SerialName("target_language") val targetLanguage: LanguageTag,
    @SerialName("resource_ids") val resourceIds: List<ResourceId>,
    val choices: List<ExerciseChoice> = emptyList(),
    @SerialName("correct_choice_ids") val correctChoiceIds: List<ChoiceId> = emptyList(),
    @SerialName("expected_text") val expectedText: String? = null,
    @SerialName("matching_pairs") val matchingPairs: List<MatchingPair> = emptyList(),
    val components: List<String> = emptyList(),
    @SerialName("correct_sequence") val correctSequence: List<String> = emptyList(),
    @SerialName("answer_mode") val answerMode: AnswerMode,
    val grading: Grading,
    val difficulty: Int,
    @SerialName("competency_ids") val competencyIds: List<CompetencyId>,
    val feedback: Feedback? = null,
    val status: LifecycleStatus,
    @SerialName("source_type") val sourceType: SourceType,
    @SerialName("validation_note") val validationNote: String? = null,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)
