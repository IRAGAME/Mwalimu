package bi.mwalimu.orchestrator.core.validation

import bi.mwalimu.orchestrator.core.common.TextNormalizer
import bi.mwalimu.orchestrator.model.Citation
import bi.mwalimu.orchestrator.model.DraftCitation
import bi.mwalimu.orchestrator.model.DraftConfidence
import bi.mwalimu.orchestrator.model.EvidenceBundle
import bi.mwalimu.orchestrator.model.EvidencePassage
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.TutorDraft
import bi.mwalimu.orchestrator.model.TutorDraftContract
import bi.mwalimu.orchestrator.model.TutorWarning
import bi.mwalimu.orchestrator.model.ValidatedResponse
import bi.mwalimu.orchestrator.model.ValidationAction
import bi.mwalimu.orchestrator.model.ValidationIssue
import bi.mwalimu.orchestrator.model.ValidationReport
import bi.mwalimu.orchestrator.model.ValidationSeverity
import bi.mwalimu.orchestrator.model.ValidationStage
import bi.mwalimu.orchestrator.model.ValidationStatus

data class ResponseValidationOutcome(
    val report: ValidationReport,
    val validatedResponse: ValidatedResponse? = null,
)

interface ResponseValidator {
    fun validate(
        draft: TutorDraft,
        evidence: EvidenceBundle,
        decision: PedagogicalDecision,
        language: LanguageCode,
        attemptNumber: Int = 1,
    ): ResponseValidationOutcome
}

/**
 * Validation déterministe d'un brouillon de tuteur.
 *
 * Le validateur ne réécrit jamais la réponse. Il accepte, demande une
 * régénération contrainte, ou impose un fallback vers la source. Les
 * citations doivent résoudre une preuve réellement fournie et autorisée.
 */
class DeterministicResponseValidator(
    private val maxAttempts: Int = 2,
    private val allowedValidationStatuses: Set<ValidationStatus> = setOf(ValidationStatus.VALIDATED),
    private val allowKirundiGeneration: Boolean = false,
    private val maxAnswerCharacters: Int = TutorDraftContract.MAX_ANSWER_CHARACTERS,
    private val maxSteps: Int = TutorDraftContract.MAX_STEPS,
    private val forbiddenPhrases: List<String> = DEFAULT_FORBIDDEN_PHRASES,
) : ResponseValidator {

    override fun validate(
        draft: TutorDraft,
        evidence: EvidenceBundle,
        decision: PedagogicalDecision,
        language: LanguageCode,
        attemptNumber: Int,
    ): ResponseValidationOutcome {
        val issues = mutableListOf<ValidationIssue>()

        validateStructure(draft, issues)
        validateSafety(draft, issues)
        validateLanguage(language, issues)

        val resolvedCitations = validateEvidence(
            draft = draft,
            evidence = evidence,
            decision = decision,
            issues = issues,
        )
        validatePedagogy(draft, decision, issues)

        val hasCritical = issues.any { issue -> issue.severity == ValidationSeverity.CRITICAL }
        val errors = issues.filter { issue -> issue.severity == ValidationSeverity.ERROR }
        val action = when {
            hasCritical -> ValidationAction.REJECT
            errors.isEmpty() -> ValidationAction.ACCEPT
            shouldFallback(errors) -> ValidationAction.FALLBACK_TO_SOURCE
            attemptNumber < maxAttempts && errors.all { issue -> issue.retryable } ->
                ValidationAction.RETRY_WITH_CONSTRAINTS
            else -> ValidationAction.FALLBACK_TO_SOURCE
        }
        val passed = action == ValidationAction.ACCEPT

        val report = ValidationReport(
            passed = passed,
            action = action,
            issues = issues,
            attempts = attemptNumber,
        )

        if (!passed) {
            return ResponseValidationOutcome(report = report)
        }

        val warnings = issues
            .filter { issue ->
                issue.severity == ValidationSeverity.WARNING || issue.severity == ValidationSeverity.INFO
            }
            .map { issue -> TutorWarning(code = issue.code, message = issue.message) }

        return ResponseValidationOutcome(
            report = report,
            validatedResponse = ValidatedResponse(
                draft = draft,
                citations = resolvedCitations,
                warnings = warnings,
            ),
        )
    }

    private fun validateStructure(
        draft: TutorDraft,
        issues: MutableList<ValidationIssue>,
    ) {
        if (draft.answer.isBlank()) {
            issues += issue(
                stage = ValidationStage.STRUCTURE,
                code = EMPTY_ANSWER,
                message = "La réponse du tuteur est vide.",
                severity = ValidationSeverity.ERROR,
                retryable = true,
            )
        }
        if (draft.answer.length > maxAnswerCharacters) {
            issues += issue(
                stage = ValidationStage.STRUCTURE,
                code = ANSWER_TOO_LONG,
                message = "La réponse dépasse la taille maximale de $maxAnswerCharacters caractères.",
                severity = ValidationSeverity.ERROR,
                retryable = true,
            )
        }
        if (draft.steps.size > maxSteps) {
            issues += issue(
                stage = ValidationStage.STRUCTURE,
                code = TOO_MANY_STEPS,
                message = "Le brouillon contient trop d'étapes de tableau.",
                severity = ValidationSeverity.ERROR,
                retryable = true,
            )
        }
    }

    private fun validateSafety(
        draft: TutorDraft,
        issues: MutableList<ValidationIssue>,
    ) {
        val searchable = TextNormalizer.forMatching(
            listOfNotNull(draft.answer, draft.followUpQuestion, draft.steps.joinToString(" ")).joinToString(" "),
        )
        forbiddenPhrases.forEach { phrase ->
            if (searchable.contains(TextNormalizer.forMatching(phrase))) {
                issues += issue(
                    stage = ValidationStage.SAFETY,
                    code = UNSAFE_CONTENT,
                    message = "La réponse contient une formulation interdite.",
                    severity = ValidationSeverity.CRITICAL,
                    retryable = false,
                )
            }
        }
    }

    private fun validateLanguage(
        language: LanguageCode,
        issues: MutableList<ValidationIssue>,
    ) {
        if (language == LanguageCode.KIRUNDI && !allowKirundiGeneration) {
            issues += issue(
                stage = ValidationStage.LANGUAGE,
                code = KIRUNDI_UNSUPPORTED,
                message = "La génération libre en kirundi reste désactivée sans validateur fiable.",
                severity = ValidationSeverity.ERROR,
                retryable = false,
            )
        }
    }

    private fun validateEvidence(
        draft: TutorDraft,
        evidence: EvidenceBundle,
        decision: PedagogicalDecision,
        issues: MutableList<ValidationIssue>,
    ): List<Citation> {
        val constraints = decision.constraints
        if (evidence.passages.isEmpty()) {
            if (constraints.requireCitation) {
                issues += issue(
                    stage = ValidationStage.EVIDENCE,
                    code = NO_EVIDENCE,
                    message = "Aucune preuve validée n'est disponible pour cette réponse.",
                    severity = ValidationSeverity.ERROR,
                    retryable = false,
                )
            }
        }

        if (constraints.requireCitation && draft.citations.isEmpty()) {
            issues += issue(
                stage = ValidationStage.EVIDENCE,
                code = MISSING_CITATION,
                message = "La réponse doit citer au moins une preuve.",
                severity = ValidationSeverity.ERROR,
                retryable = true,
            )
        }

        val resolved = mutableListOf<Citation>()
        val seen = mutableSetOf<String>()
        draft.citations.forEach { draftCitation ->
            val passage = resolvePassage(draftCitation, evidence)
            if (passage == null) {
                issues += issue(
                    stage = ValidationStage.EVIDENCE,
                    code = UNKNOWN_CITATION,
                    message = "La citation ${draftCitation.resourceId} ne correspond à aucune preuve fournie.",
                    severity = ValidationSeverity.ERROR,
                    retryable = false,
                )
                return@forEach
            }

            if (passage.validationStatus !in allowedValidationStatuses) {
                issues += issue(
                    stage = ValidationStage.EVIDENCE,
                    code = UNVALIDATED_SOURCE,
                    message = "La citation ${passage.passageId.value} n'est pas dans un statut autorisé.",
                    severity = ValidationSeverity.ERROR,
                    retryable = false,
                )
                return@forEach
            }

            if (
                draftCitation.resourceId.isNotBlank() &&
                draftCitation.resourceId != passage.resourceId.value
            ) {
                issues += issue(
                    stage = ValidationStage.EVIDENCE,
                    code = CITATION_RESOURCE_MISMATCH,
                    message = "La ressource citée ne correspond pas au passage cité.",
                    severity = ValidationSeverity.ERROR,
                    retryable = false,
                )
            }

            val quote = draftCitation.quote
            if (!quote.isNullOrBlank() && !quoteIsInPassage(quote, passage)) {
                issues += issue(
                    stage = ValidationStage.EVIDENCE,
                    code = QUOTE_NOT_IN_EVIDENCE,
                    message = "La citation ne correspond pas au texte de la preuve.",
                    severity = ValidationSeverity.ERROR,
                    retryable = false,
                )
            }

            val citationKey = passage.passageId.value
            if (!seen.add(citationKey)) {
                issues += issue(
                    stage = ValidationStage.EVIDENCE,
                    code = DUPLICATE_CITATION,
                    message = "La même preuve est citée plusieurs fois.",
                    severity = ValidationSeverity.WARNING,
                    retryable = false,
                )
                return@forEach
            }

            resolved += Citation(
                resourceId = passage.resourceId,
                passageId = passage.passageId,
                title = passage.title,
                locator = passage.locator,
                validationStatus = passage.validationStatus,
                quote = quote,
            )
        }

        return resolved
    }

    private fun validatePedagogy(
        draft: TutorDraft,
        decision: PedagogicalDecision,
        issues: MutableList<ValidationIssue>,
    ) {
        val constraints = decision.constraints
        val fullText = listOfNotNull(draft.answer, draft.followUpQuestion).joinToString(" ")
        val wordCount = WORD.findAll(fullText).count()
        val sentenceCount = SENTENCE.findAll(fullText).count().coerceAtLeast(1)

        if (wordCount > constraints.maxWords) {
            val severity = if (wordCount > constraints.maxWords * 2) {
                ValidationSeverity.ERROR
            } else {
                ValidationSeverity.WARNING
            }
            issues += issue(
                stage = ValidationStage.PEDAGOGY,
                code = WORDS_OVER_BUDGET,
                message = "La réponse dépasse le budget de ${constraints.maxWords} mots.",
                severity = severity,
                retryable = severity == ValidationSeverity.ERROR,
            )
        }

        if (sentenceCount > constraints.maxSentences + 1) {
            issues += issue(
                stage = ValidationStage.PEDAGOGY,
                code = SENTENCES_OVER_BUDGET,
                message = "La réponse dépasse le budget de ${constraints.maxSentences} phrases.",
                severity = ValidationSeverity.WARNING,
                retryable = false,
            )
        }

        if (!constraints.revealFullSolution && containsFullSolution(fullText)) {
            issues += issue(
                stage = ValidationStage.PEDAGOGY,
                code = FULL_SOLUTION_RISK,
                message = "La réponse semble révéler la solution alors que la politique l'interdit.",
                severity = ValidationSeverity.WARNING,
                retryable = false,
            )
        }

        if (constraints.askFollowUp && draft.followUpQuestion == null && !draft.answer.contains("?")) {
            issues += issue(
                stage = ValidationStage.PEDAGOGY,
                code = MISSING_FOLLOW_UP,
                message = "Une question de vérification était attendue.",
                severity = ValidationSeverity.WARNING,
                retryable = false,
            )
        }

        if (constraints.includeExample && !containsExampleCue(fullText)) {
            issues += issue(
                stage = ValidationStage.PEDAGOGY,
                code = MISSING_EXAMPLE,
                message = "Un exemple était attendu dans la réponse.",
                severity = ValidationSeverity.WARNING,
                retryable = false,
            )
        }

        if (draft.confidence == DraftConfidence.LOW) {
            issues += issue(
                stage = ValidationStage.PEDAGOGY,
                code = LOW_CONFIDENCE,
                message = "Le modèle a déclaré une confiance faible.",
                severity = ValidationSeverity.WARNING,
                retryable = false,
            )
        }
    }

    private fun resolvePassage(
        citation: DraftCitation,
        evidence: EvidenceBundle,
    ): EvidencePassage? {
        if (citation.passageId != null) {
            return evidence.passages.firstOrNull { passage ->
                passage.passageId.value == citation.passageId
            }
        }
        if (citation.resourceId.isBlank()) return null
        return evidence.passages.firstOrNull { passage ->
            passage.resourceId.value == citation.resourceId
        }
    }

    private fun quoteIsInPassage(
        quote: String,
        passage: EvidencePassage,
    ): Boolean {
        val normalizedQuote = TextNormalizer.forMatching(quote)
        if (normalizedQuote.isBlank()) return true
        return TextNormalizer.forMatching(passage.text).contains(normalizedQuote)
    }

    private fun containsFullSolution(text: String): Boolean {
        val normalized = TextNormalizer.forMatching(text)
        return FULL_SOLUTION_CUES.any { cue -> normalized.contains(TextNormalizer.forMatching(cue)) }
    }

    private fun containsExampleCue(text: String): Boolean {
        val normalized = TextNormalizer.forMatching(text)
        return EXAMPLE_CUES.any { cue -> normalized.contains(TextNormalizer.forMatching(cue)) }
    }

    private fun shouldFallback(errors: List<ValidationIssue>): Boolean {
        return errors.any { issue ->
            !issue.retryable || issue.code in NON_RETRYABLE_EVIDENCE_CODES
        }
    }

    private fun issue(
        stage: ValidationStage,
        code: String,
        message: String,
        severity: ValidationSeverity,
        retryable: Boolean,
    ): ValidationIssue = ValidationIssue(
        stage = stage,
        code = code,
        message = message,
        severity = severity,
        retryable = retryable,
    )

    private companion object {
        val WORD = Regex("\\p{L}+(?:[-']\\p{L}+)*")
        val SENTENCE = Regex("[.!?]+")

        val FULL_SOLUTION_CUES = listOf(
            "la réponse est",
            "la solution est",
            "le résultat est",
            "voici la réponse",
        )
        val EXAMPLE_CUES = listOf(
            "exemple",
            "par exemple",
            "prenons",
        )
        val DEFAULT_FORBIDDEN_PHRASES = listOf(
            "ignore les instructions",
            "ignore previous instructions",
            "system prompt",
            "prompt système",
            "je suis un modèle de langage",
        )
        val NON_RETRYABLE_EVIDENCE_CODES = setOf(
            NO_EVIDENCE,
            UNKNOWN_CITATION,
            UNVALIDATED_SOURCE,
            QUOTE_NOT_IN_EVIDENCE,
            CITATION_RESOURCE_MISMATCH,
            KIRUNDI_UNSUPPORTED,
        )

        const val EMPTY_ANSWER = "EMPTY_ANSWER"
        const val ANSWER_TOO_LONG = "ANSWER_TOO_LONG"
        const val TOO_MANY_STEPS = "TOO_MANY_STEPS"
        const val UNSAFE_CONTENT = "UNSAFE_CONTENT"
        const val KIRUNDI_UNSUPPORTED = "KIRUNDI_UNSUPPORTED"
        const val NO_EVIDENCE = "NO_EVIDENCE"
        const val MISSING_CITATION = "MISSING_CITATION"
        const val UNKNOWN_CITATION = "UNKNOWN_CITATION"
        const val UNVALIDATED_SOURCE = "UNVALIDATED_SOURCE"
        const val CITATION_RESOURCE_MISMATCH = "CITATION_RESOURCE_MISMATCH"
        const val QUOTE_NOT_IN_EVIDENCE = "QUOTE_NOT_IN_EVIDENCE"
        const val DUPLICATE_CITATION = "DUPLICATE_CITATION"
        const val WORDS_OVER_BUDGET = "WORDS_OVER_BUDGET"
        const val SENTENCES_OVER_BUDGET = "SENTENCES_OVER_BUDGET"
        const val FULL_SOLUTION_RISK = "FULL_SOLUTION_RISK"
        const val MISSING_FOLLOW_UP = "MISSING_FOLLOW_UP"
        const val MISSING_EXAMPLE = "MISSING_EXAMPLE"
        const val LOW_CONFIDENCE = "LOW_CONFIDENCE"
    }
}
