package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Objective(
    @SerialName("objective_id") val objectiveId: ObjectiveId,
    val text: String,
    @SerialName("competency_ids") val competencyIds: List<CompetencyId>,
    val status: LifecycleStatus,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)

@Serializable
data class CompetencyRef(
    @SerialName("competency_id") val competencyId: CompetencyId,
    val label: String,
    val description: String? = null,
    val status: LifecycleStatus? = null,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)

@Serializable
data class Prerequisite(
    @SerialName("prerequisite_id") val prerequisiteId: PrerequisiteId,
    val text: String,
    val status: LifecycleStatus,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)

@Serializable
data class Reference(
    @SerialName("reference_id") val referenceId: ReferenceId,
    val title: String,
    val type: ReferenceType,
    val citation: String? = null,
    val url: String? = null,
    val page: Int? = null,
    val verified: Boolean,
)

@Serializable
data class ContentBlock(
    @SerialName("block_id") val blockId: BlockId,
    val type: ContentBlockType,
    val language: LanguageTag,
    val text: String? = null,
    @SerialName("resource_id") val resourceId: ResourceId? = null,
    val status: LifecycleStatus,
    @SerialName("source_reference_ids") val sourceReferenceIds: List<ReferenceId> = emptyList(),
)

@Serializable
data class RubricItem(
    val criterion: String,
    @SerialName("max_score") val maxScore: Int,
)

@Serializable
data class Grading(
    @SerialName("max_score") val maxScore: Int,
    @SerialName("pass_score") val passScore: Int,
    @SerialName("case_sensitive") val caseSensitive: Boolean? = null,
    @SerialName("trim_whitespace") val trimWhitespace: Boolean? = null,
    @SerialName("accepted_answers") val acceptedAnswers: List<String> = emptyList(),
    val rubric: List<RubricItem> = emptyList(),
)

@Serializable
data class Feedback(
    val correct: String? = null,
    val incorrect: String? = null,
    val explanation: String? = null,
)
