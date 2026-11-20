package bi.mwalimu.education.core.validation

import bi.mwalimu.education.core.model.RelativePath
import bi.mwalimu.education.core.model.ValidationCheck
import bi.mwalimu.education.core.model.ValidationState

enum class IssueSeverity {
    ERROR,
    WARNING,
}

data class ValidationIssue(
    val code: String,
    val message: String,
    val path: String? = null,
    val severity: IssueSeverity = IssueSeverity.ERROR,
)

data class ValidationOutcome(
    val checks: List<ValidationCheck>,
) {
    val errors: List<ValidationCheck>
        get() = checks.filter { it.status == ValidationState.FAIL }

    val warnings: List<ValidationCheck>
        get() = checks.filter { it.status == ValidationState.WARN }

    val isSuccess: Boolean
        get() = errors.isEmpty()

    val passedCount: Int
        get() = checks.count { it.status == ValidationState.PASS }

    fun issues(): List<ValidationIssue> = checks
        .filter { it.status == ValidationState.FAIL || it.status == ValidationState.WARN }
        .map {
            ValidationIssue(
                code = it.code,
                message = it.message,
                path = it.path?.value,
                severity = if (it.status == ValidationState.WARN) IssueSeverity.WARNING else IssueSeverity.ERROR,
            )
        }

    companion object {
        fun singleFailure(code: String, message: String, path: String? = null): ValidationOutcome =
            ValidationOutcome(
                listOf(
                    ValidationCheck(
                        code = code,
                        status = ValidationState.FAIL,
                        message = message,
                        path = path?.let(::RelativePath),
                    ),
                ),
            )
    }
}
