package bi.mwalimu.education.core.model

import kotlinx.serialization.Serializable

/**
 * Canonical identifier rules from docs/DATA_MODEL.md and schemas/common.schema.json.
 *
 * Value objects reject invalid identifiers at construction time. A document that
 * contains an invalid identifier therefore cannot silently become a domain
 * object; the repository reports an explicit load error instead.
 */
object IdentifierRules {
    val MODULE = Regex("^[A-Z]{2}-G[0-9]{1,2}-[A-Z]{3}-[0-9]{3}$")
    val LESSON = Regex("^[A-Z]{3}-G[0-9]{1,2}-[0-9]{3}$")
    val SEQUENCE = Regex("^[A-Z]{3}-G[0-9]{1,2}-S[0-9]{2}$")
    val OBJECTIVE = Regex("^(OBJ|GOBJ)-[A-Z0-9-]{3,70}$")
    val COMPETENCY = Regex("^COMP-[A-Z0-9-]{3,70}$")
    val PREREQUISITE = Regex("^PRE-[A-Z0-9-]{3,70}$")
    val ACTIVITY = Regex("^ACT-[A-Z0-9-]{3,70}$")
    val BLOCK = Regex("^BLK-[A-Z0-9-]{3,70}$")
    val RESOURCE = Regex("^RES-[A-Z0-9-]{3,80}$")
    val EXERCISE = Regex("^EX-[A-Z0-9-]{3,80}$")
    val ASSESSMENT = Regex("^AS-[A-Z0-9-]{3,80}$")
    val REFERENCE = Regex("^REF-[A-Z0-9-]{3,80}$")
    val DOCUMENT = Regex("^DOC-[A-Z0-9-]{3,96}$")
    val JOB = Regex("^JOB-[A-Z0-9-]{3,96}$")
    val PROPOSAL = Regex("^PROP-[A-Z0-9-]{3,96}$")
    val VALIDATION_RECORD = Regex("^VALR-[A-Z0-9-]{3,96}$")
    val PROPOSAL_NODE = Regex("^NODE-[A-Z0-9-]{1,80}$")
    val CHOICE = Regex("^[A-Z0-9][A-Z0-9_-]{0,15}$")
    val SEMVER = Regex("^(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)(-[0-9A-Za-z.-]+)?(\\+[0-9A-Za-z.-]+)?$")
    val SCHEMA_VERSION = Regex("^[0-9]+\\.[0-9]+$")
    val SHA256 = Regex("^[a-f0-9]{64}$")
    val LANGUAGE = Regex("^(rn|fr|en|sw|[a-z]{2,3})(-[A-Za-z0-9]{2,8})*$")
    val COUNTRY = Regex("^[A-Z]{2}$")
    val GRADE = Regex("^G[0-9]{1,2}$")
    val SUBJECT = Regex("^[A-Z]{3}$")
    val RELATIVE_PATH = Regex("^(?!/)(?!.*(?:^|/)\\.\\.(?:/|$))(?!.*\\\\)[A-Za-z0-9][A-Za-z0-9._/-]*$")

    fun requireMatch(regex: Regex, value: String, label: String): String {
        require(regex.matches(value)) { "$label invalide : $value" }
        return value
    }
}

@Serializable
@JvmInline
value class ModuleId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.MODULE, value, "ModuleId") }
}

@Serializable
@JvmInline
value class LessonId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.LESSON, value, "LessonId") }
}

@Serializable
@JvmInline
value class SequenceId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.SEQUENCE, value, "SequenceId") }
}

@Serializable
@JvmInline
value class ObjectiveId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.OBJECTIVE, value, "ObjectiveId") }
}

@Serializable
@JvmInline
value class CompetencyId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.COMPETENCY, value, "CompetencyId") }
}

@Serializable
@JvmInline
value class PrerequisiteId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.PREREQUISITE, value, "PrerequisiteId") }
}

@Serializable
@JvmInline
value class ActivityId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.ACTIVITY, value, "ActivityId") }
}

@Serializable
@JvmInline
value class BlockId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.BLOCK, value, "BlockId") }
}

@Serializable
@JvmInline
value class ResourceId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.RESOURCE, value, "ResourceId") }
}

@Serializable
@JvmInline
value class ExerciseId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.EXERCISE, value, "ExerciseId") }
}

@Serializable
@JvmInline
value class AssessmentId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.ASSESSMENT, value, "AssessmentId") }
}

@Serializable
@JvmInline
value class ReferenceId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.REFERENCE, value, "ReferenceId") }
}

@Serializable
@JvmInline
value class DocumentId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.DOCUMENT, value, "DocumentId") }
}

@Serializable
@JvmInline
value class JobId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.JOB, value, "JobId") }
}

@Serializable
@JvmInline
value class ProposalId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.PROPOSAL, value, "ProposalId") }
}

@Serializable
@JvmInline
value class ValidationRecordId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.VALIDATION_RECORD, value, "ValidationRecordId") }
}

@Serializable
@JvmInline
value class ChoiceId(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.CHOICE, value, "ChoiceId") }
}

@Serializable
@JvmInline
value class SchemaVersion(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.SCHEMA_VERSION, value, "SchemaVersion") }
}

@Serializable
@JvmInline
value class SemVer(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.SEMVER, value, "SemVer") }
}

@Serializable
@JvmInline
value class Sha256(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.SHA256, value, "Sha256") }
}

@Serializable
@JvmInline
value class LanguageTag(val value: String) {
    init { IdentifierRules.requireMatch(IdentifierRules.LANGUAGE, value, "LanguageTag") }

    companion object {
        val KIRUNDI = LanguageTag("rn")
        val FRENCH = LanguageTag("fr")
    }
}

@Serializable
@JvmInline
value class RelativePath(val value: String) {
    init {
        require(value.length in 1..255) { "RelativePath invalide : longueur hors limites ($value)" }
        require(IdentifierRules.RELATIVE_PATH.matches(value)) { "RelativePath invalide : $value" }
    }

    fun child(name: String): RelativePath = RelativePath("$value/$name")
}
