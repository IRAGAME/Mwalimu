package bi.mwalimu.education.documents.validation

import bi.mwalimu.education.core.model.SemVer
import bi.mwalimu.education.core.model.ValidationDimensionName
import bi.mwalimu.education.core.model.ValidationDimensionResult
import bi.mwalimu.education.core.model.ValidationRecord
import bi.mwalimu.education.core.model.ValidationRecordId
import bi.mwalimu.education.core.model.ValidationRecordStatus
import bi.mwalimu.education.core.model.ValidationState
import bi.mwalimu.education.core.model.ValidationSubjectType
import bi.mwalimu.education.documents.storage.DocumentStore
import bi.mwalimu.education.documents.util.Ids
import bi.mwalimu.education.documents.util.Timeline

data class ValidationDimensionInput(
    val dimension: ValidationDimensionName,
    val status: ValidationState,
    val reviewer: String? = null,
    val comment: String? = null,
)

data class ValidationReviewRequest(
    val subjectType: ValidationSubjectType,
    val subjectId: String,
    val subjectVersion: SemVer? = null,
    val dimensions: List<ValidationDimensionInput>,
    val reviewerIdentity: String,
    val comments: List<String> = emptyList(),
    val supersedesRecordId: ValidationRecordId? = null,
    val revalidationRequired: Boolean = false,
)

class ValidationWorkflowService(
    private val store: DocumentStore,
    private val timeline: Timeline,
) {
    fun review(request: ValidationReviewRequest): ValidationRecord {
        if (request.subjectId.isBlank()) throw ValidationWorkflowException("subject_id est obligatoire.")
        if (!Regex("^[A-Z][A-Z0-9]*(-[A-Z0-9]+)*$").matches(request.subjectId)) {
            throw ValidationWorkflowException("subject_id invalide : ${request.subjectId}")
        }
        if (request.reviewerIdentity.isBlank()) throw ValidationWorkflowException("Un réviseur est obligatoire.")
        if (request.dimensions.isEmpty()) throw ValidationWorkflowException("Au moins une dimension est requise.")
        val names = request.dimensions.map { it.dimension }
        if (names.size != names.toSet().size) throw ValidationWorkflowException("Dimensions dupliquées.")
        val superseded = request.supersedesRecordId?.let { store.validationRecord(it.value) }
        if (request.supersedesRecordId != null && superseded == null) {
            throw ValidationWorkflowException("Enregistrement remplacé introuvable : ${request.supersedesRecordId.value}")
        }
        val now = timeline.now()
        val dimensions = request.dimensions.map { input ->
            ValidationDimensionResult(
                dimension = input.dimension,
                status = input.status,
                reviewer = input.reviewer ?: request.reviewerIdentity,
                comment = input.comment,
                checkedAt = if (input.status == ValidationState.PENDING || input.status == ValidationState.NOT_RUN) {
                    null
                } else {
                    now
                },
            )
        }
        val status = overall(dimensions)
        val record = ValidationRecord(
            recordId = ValidationRecordId(Ids.validationRecord()),
            subjectType = request.subjectType,
            subjectId = request.subjectId,
            subjectVersion = request.subjectVersion,
            dimensions = dimensions,
            overallStatus = status,
            reviewerIdentity = request.reviewerIdentity,
            reviewedAt = now,
            comments = request.comments,
            supersedesRecordId = request.supersedesRecordId,
            revalidationRequired = request.revalidationRequired || superseded != null,
            createdAt = now,
        )
        store.saveValidationRecord(record)
        return record
    }

    fun revoke(recordId: ValidationRecordId, reviewer: String, comment: String): ValidationRecord {
        val previous = store.validationRecord(recordId.value)
            ?: throw ValidationWorkflowException("Enregistrement introuvable : ${recordId.value}")
        if (reviewer.isBlank() || comment.isBlank()) {
            throw ValidationWorkflowException("La révocation exige un réviseur et un commentaire.")
        }
        val now = timeline.now()
        val record = ValidationRecord(
            recordId = ValidationRecordId(Ids.validationRecord()),
            subjectType = previous.subjectType,
            subjectId = previous.subjectId,
            subjectVersion = previous.subjectVersion,
            dimensions = previous.dimensions,
            overallStatus = ValidationRecordStatus.REVOKED,
            reviewerIdentity = reviewer,
            reviewedAt = now,
            comments = listOf(comment),
            supersedesRecordId = previous.recordId,
            revalidationRequired = true,
            createdAt = now,
        )
        store.saveValidationRecord(record)
        return record
    }

    fun recordsFor(subjectType: ValidationSubjectType, subjectId: String): List<ValidationRecord> =
        store.validationRecords().filter { it.subjectType == subjectType && it.subjectId == subjectId }

    fun latestFor(subjectType: ValidationSubjectType, subjectId: String): ValidationRecord? =
        recordsFor(subjectType, subjectId).maxByOrNull { it.createdAt }

    fun overall(dimensions: List<ValidationDimensionResult>): ValidationRecordStatus = when {
        dimensions.any { it.status == ValidationState.FAIL } -> ValidationRecordStatus.REJECTED
        dimensions.all { it.status == ValidationState.PASS || it.status == ValidationState.NOT_APPLICABLE } ->
            ValidationRecordStatus.APPROVED
        else -> ValidationRecordStatus.PENDING
    }
}

class ValidationWorkflowException(message: String) : RuntimeException(message)
