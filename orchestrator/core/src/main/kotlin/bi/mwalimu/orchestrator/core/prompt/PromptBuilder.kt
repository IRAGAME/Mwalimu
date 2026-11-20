package bi.mwalimu.orchestrator.core.prompt

import bi.mwalimu.orchestrator.core.common.TokenEstimator
import bi.mwalimu.orchestrator.core.common.coreFailure
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.EvidenceBundle
import bi.mwalimu.orchestrator.model.EvidencePassage
import bi.mwalimu.orchestrator.model.ExpectedInput
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.PedagogicalDecision
import bi.mwalimu.orchestrator.model.PedagogicalStrategy
import bi.mwalimu.orchestrator.model.PromptBundle
import bi.mwalimu.orchestrator.model.PromptMessage
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.ResponseFormat
import bi.mwalimu.orchestrator.model.TurnContext
import bi.mwalimu.orchestrator.model.TutorDraftContract

interface PromptBuilder {
    fun build(
        context: TurnContext,
        evidence: EvidenceBundle,
        decision: PedagogicalDecision,
    ): OrchestratorResult<PromptBundle>
}

/**
 * Construit un prompt versionné à partir d'un contexte déjà borné.
 *
 * Le prompt interdit au modèle d'inventer des sources et lui demande un objet
 * JSON conforme au schéma `tutor-draft-v1`. La validation de cet objet reste
 * du ressort de la Phase 5.
 */
class VersionedPromptBuilder(
    private val config: OrchestratorConfig = OrchestratorConfig(),
    private val allowKirundiGeneration: Boolean = false,
) : PromptBuilder {

    override fun build(
        context: TurnContext,
        evidence: EvidenceBundle,
        decision: PedagogicalDecision,
    ): OrchestratorResult<PromptBundle> {
        val language = context.normalizedInput.language
        if (language == LanguageCode.KIRUNDI && !allowKirundiGeneration) {
            return coreFailure(
                code = OrchestratorErrorCode.LANGUAGE_NOT_SUPPORTED,
                debugMessage = "Free Kirundi generation is disabled until a reliable validator exists.",
                recommendedAction = RecoveryAction.FALLBACK_TO_SOURCE,
            )
        }

        val system = buildSystemPrompt(context, decision)
        val messages = buildMessages(context, evidence, decision)
        val estimatedTokens = TokenEstimator.estimate(system) +
            TokenEstimator.estimateAll(messages.map { message -> message.content }) +
            PROMPT_OVERHEAD_TOKENS

        if (estimatedTokens > config.maxInputTokens) {
            return coreFailure(
                code = OrchestratorErrorCode.CONTEXT_LIMIT_EXCEEDED,
                debugMessage = "Estimated prompt tokens $estimatedTokens exceed budget ${config.maxInputTokens}.",
                recommendedAction = RecoveryAction.REDUCE_CONTEXT,
            )
        }

        return OrchestratorResult.Success(
            PromptBundle(
                system = system,
                messages = messages,
                responseFormat = ResponseFormat.Json(TutorDraftContract.SCHEMA_ID),
                templateId = TEMPLATE_ID,
                templateVersion = config.promptVersion,
                estimatedInputTokens = estimatedTokens,
            ),
        )
    }

    private fun buildSystemPrompt(
        context: TurnContext,
        decision: PedagogicalDecision,
    ): String {
        val constraints = decision.constraints
        val languageName = languageName(context.normalizedInput.language)
        return buildString {
            appendLine("Tu es MWALIMU, tuteur scolaire hors ligne pour les élèves burundais.")
            appendLine("Tu réponds en $languageName.")
            appendLine("Niveau de l'élève : ${context.learnerProfile.grade.value}.")
            appendLine("Stratégie pédagogique imposée : ${decision.strategy.name} (${decision.reasonCode}).")
            appendLine("Difficulté : ${decision.difficulty.name}.")
            appendLine("Règles absolues :")
            appendLine("- Utilise uniquement les preuves fournies dans le message de preuves.")
            appendLine("- N'invente jamais une règle, un exemple ou une source absent des preuves.")
            appendLine("- Si les preuves sont insuffisantes, dis-le clairement et propose de reformuler.")
            appendLine("- Réponds en ${constraints.maxSentences} phrases maximum et ${constraints.maxWords} mots maximum.")
            if (decision.strategy == PedagogicalStrategy.EXPLAIN) {
                appendLine(
                    "- Appuie-toi sur tous les éléments pertinents de la preuve ; " +
                        "ne te limite pas au premier exemple ou à la première cause.",
                )
            }
            if (constraints.requireCitation) {
                appendLine("- Chaque affirmation pédagogique doit citer un identifiant de preuve [P1], [P2], etc.")
            }
            if (constraints.includeExample) {
                appendLine("- Inclus un exemple simple et concret.")
            }
            if (constraints.simplifyVocabulary) {
                appendLine("- Utilise un vocabulaire très simple et des phrases courtes.")
            }
            if (!constraints.revealFullSolution) {
                appendLine("- Ne révèle pas la solution complète ; guide l'élève par étapes.")
            }
            if (constraints.askFollowUp) {
                appendLine("- Termine par une question courte pour vérifier la compréhension.")
            } else {
                appendLine("- Ne pose pas de question de suivi.")
            }
            appendLine("- Ne produis aucune action de tableau ni aucun contenu hors du schéma JSON demandé.")
            appendLine("Format de sortie obligatoire :")
            appendLine(TutorDraftContract.promptInstruction)
        }.trim()
    }

    private fun buildMessages(
        context: TurnContext,
        evidence: EvidenceBundle,
        decision: PedagogicalDecision,
    ): List<PromptMessage> {
        val messages = mutableListOf<PromptMessage>()

        messages += PromptMessage(
            role = PromptRole.SYSTEM,
            content = buildContextMessage(context, decision),
        )
        messages += PromptMessage(
            role = PromptRole.SYSTEM,
            content = buildEvidenceMessage(evidence, decision),
        )

        context.conversationSummary?.let { summary ->
            messages += PromptMessage(
                role = PromptRole.SYSTEM,
                content = "Résumé des échanges précédents : ${summary.text}",
            )
        }

        context.recentConversation.forEach { turn ->
            val role = when (turn.role) {
                ConversationRole.STUDENT -> PromptRole.USER
                ConversationRole.TUTOR -> PromptRole.ASSISTANT
                ConversationRole.SYSTEM -> PromptRole.SYSTEM
            }
            messages += PromptMessage(role = role, content = turn.text)
        }

        messages += PromptMessage(
            role = PromptRole.USER,
            content = context.normalizedInput.normalizedContent,
        )
        return messages
    }

    private fun buildContextMessage(
        context: TurnContext,
        decision: PedagogicalDecision,
    ): String = buildString {
        appendLine("CONTEXTE PÉDAGOGIQUE")
        appendLine("Langue préférée de l'élève : ${context.learnerProfile.preferredLanguage.bcp47}.")
        appendLine("Rythme demandé : ${context.learnerProfile.preferences.explanationPace.name}.")
        appendLine("Statut de session : ${context.session.status.name}.")
        appendLine("Activité courante : ${context.session.currentActivityId?.value ?: "aucune"}.")
        appendLine("Exercice courant : ${context.session.currentExerciseId?.value ?: "aucun"}.")
        appendLine("Stratégie : ${decision.strategy.name}.")
        appendLine("Attente de réponse : ${decision.nextExpectedInput.name}.")
        if (context.learnerProfile.difficulties.isNotEmpty()) {
            appendLine("Difficultés connues : ${context.learnerProfile.difficulties.joinToString { it.value }}.")
        }
        val lesson = context.lesson
        if (lesson == null) {
            appendLine("Aucune leçon active chargée.")
        } else {
            appendLine("Leçon : ${lesson.title} (${lesson.lessonId.value}).")
            appendLine("Résumé de leçon : ${lesson.summary}")
            if (lesson.objectives.isNotEmpty()) {
                appendLine("Objectifs :")
                lesson.objectives.forEach { objective ->
                    appendLine("- ${objective.description}")
                }
            }
        }
    }.trim()

    private fun buildEvidenceMessage(
        evidence: EvidenceBundle,
        decision: PedagogicalDecision,
    ): String {
        if (evidence.passages.isEmpty()) {
            return buildString {
                appendLine("PREUVES")
                appendLine("Aucune preuve validée n'a été trouvée pour cette question.")
                appendLine("Tu ne dois pas inventer d'explication. Dis que la source n'est pas disponible.")
                if (decision.nextExpectedInput != ExpectedInput.NONE) {
                    appendLine("Propose à l'élève de reformuler ou de choisir une autre question.")
                }
            }.trim()
        }

        return buildString {
            appendLine("PREUVES")
            evidence.passages.forEachIndexed { index, passage ->
                appendPassage(index + 1, passage)
            }
            appendLine("Utilise uniquement ces extraits. Les identifiants entre crochets sont les références à citer.")
        }.trim()
    }

    private fun StringBuilder.appendPassage(index: Int, passage: EvidencePassage) {
        appendLine("[P$index] resource=${passage.resourceId.value} passage=${passage.passageId.value}")
        appendLine("Titre : ${passage.title}")
        appendLine("Statut : ${passage.validationStatus.name}")
        passage.locator?.let { locator -> appendLine("Localisation : $locator") }
        appendLine("Extrait : ${passage.text}")
        appendLine()
    }

    private fun languageName(language: LanguageCode): String = when (language) {
        LanguageCode.FRENCH -> "français"
        LanguageCode.KIRUNDI -> "kirundi"
        LanguageCode.ENGLISH -> "anglais"
        else -> language.bcp47
    }

    private companion object {
        const val TEMPLATE_ID = "tutor-answer"
        const val PROMPT_OVERHEAD_TOKENS = 64
    }
}
