package bi.mwalimu.orchestrator.model

private fun requireId(value: String, label: String) {
    require(value.isNotBlank()) { "$label must not be blank" }
}

@JvmInline
value class StudentId(val value: String) {
    init { requireId(value, "StudentId") }
}

@JvmInline
value class SessionId(val value: String) {
    init { requireId(value, "SessionId") }
}

@JvmInline
value class TurnId(val value: String) {
    init { requireId(value, "TurnId") }
}

@JvmInline
value class InputId(val value: String) {
    init { requireId(value, "InputId") }
}

@JvmInline
value class RequestId(val value: String) {
    init { requireId(value, "RequestId") }
}

@JvmInline
value class LessonId(val value: String) {
    init { requireId(value, "LessonId") }
}

@JvmInline
value class ModuleId(val value: String) {
    init { requireId(value, "ModuleId") }
}

@JvmInline
value class SubjectId(val value: String) {
    init { requireId(value, "SubjectId") }
}

@JvmInline
value class ActivityId(val value: String) {
    init { requireId(value, "ActivityId") }
}

@JvmInline
value class ExerciseId(val value: String) {
    init { requireId(value, "ExerciseId") }
}

@JvmInline
value class ResourceId(val value: String) {
    init { requireId(value, "ResourceId") }
}

@JvmInline
value class PassageId(val value: String) {
    init { requireId(value, "PassageId") }
}

@JvmInline
value class CompetencyId(val value: String) {
    init { requireId(value, "CompetencyId") }
}

@JvmInline
value class ObjectiveId(val value: String) {
    init { requireId(value, "ObjectiveId") }
}

@JvmInline
value class BoardActionId(val value: String) {
    init { requireId(value, "BoardActionId") }
}

@JvmInline
value class BoardBatchId(val value: String) {
    init { requireId(value, "BoardBatchId") }
}
