package bi.mwalimu.education.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One dimension of a human review. Technical validation, official-source
 * verification, pedagogical review, linguistic review, resource quality and
 * rights are deliberately independent.
 */
@Serializable
data class ValidationDimensionResult(
    val dimension: ValidationDimensionName,
    val status: ValidationState,
    val reviewer: String? = null,
    val comment: String? = null,
    @SerialName("checked_at") val checkedAt: String? = null,
)

/**
 * Immutable review record. Changing a validated subject requires a new record;
 * the previous one remains readable for audit purposes.
 */
@Serializable
data class ValidationRecord(
    @SerialName("record_id") val recordId: ValidationRecordId,
    @SerialName("subject_type") val subjectType: ValidationSubjectType,
    @SerialName("subject_id") val subjectId: String,
    @SerialName("subject_version") val subjectVersion: SemVer? = null,
    val dimensions: List<ValidationDimensionResult>,
    @SerialName("overall_status") val overallStatus: ValidationRecordStatus,
    @SerialName("reviewer_identity") val reviewerIdentity: String,
    @SerialName("reviewed_at") val reviewedAt: String,
    val comments: List<String> = emptyList(),
    @SerialName("supersedes_record_id") val supersedesRecordId: ValidationRecordId? = null,
    @SerialName("revalidation_required") val revalidationRequired: Boolean = false,
    @SerialName("created_at") val createdAt: String,
)

/**
 * Pure publication policy shared by the content validator and the documentary
 * workflow. It never promotes content automatically.
 */
object PublicationPolicy {
    fun mayPublish(
        metadata: ValidationSummary,
        report: ValidationReport,
        provenance: Collection<SourceReference> = emptyList(),
    ): Boolean {
        val axes = metadata.technical == ValidationState.PASS &&
            metadata.pedagogical == ValidationState.PASS &&
            metadata.linguistic == ValidationState.PASS &&
            report.technical.status == ValidationState.PASS &&
            report.pedagogical.status == ValidationState.PASS &&
            report.linguistic.status == ValidationState.PASS
        return axes && provenance.all { it.validationStatus == SourceValidationStatus.VERIFIED }
    }
}
