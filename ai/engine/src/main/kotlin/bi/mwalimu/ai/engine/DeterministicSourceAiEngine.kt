package bi.mwalimu.ai.engine

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.AiCapabilities
import bi.mwalimu.orchestrator.model.FinishReason
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.GenerationResponse
import bi.mwalimu.orchestrator.model.GenerationStreamEvent
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.PromptBundle
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.TokenUsage
import bi.mwalimu.orchestrator.model.TutorDraftContract
import bi.mwalimu.orchestrator.spi.AiEnginePort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * Double de l'AI Engine pour l'intégration et la démonstration.
 *
 * Ce moteur n'est pas un LLM. Il ne produit aucune connaissance nouvelle : il
 * recopie un extrait déjà fourni dans le prompt, avec ses identifiants de
 * citation, puis laisse le validateur de l'Orchestrateur décider. Il permet de
 * tester le câblage complet hors ligne avant l'arrivée du moteur réel.
 *
 * Il ne doit pas être présenté comme le moteur pédagogique de production.
 */
class DeterministicSourceAiEngine(
    private val modelId: String = DEFAULT_MODEL_ID,
) : AiEnginePort {

    private val json = Json {
        encodeDefaults = true
        explicitNulls = false
    }

    override suspend fun capabilities(): OrchestratorResult<AiCapabilities> =
        OrchestratorResult.Success(
            AiCapabilities(
                modelId = modelId,
                contextWindowTokens = 4_096,
                maxOutputTokens = 768,
                supportedLanguages = setOf(LanguageCode.FRENCH),
                supportsJsonMode = true,
                supportsStreaming = true,
                supportedResponseSchemas = setOf(TutorDraftContract.SCHEMA_ID),
            ),
        )

    override suspend fun generate(
        request: GenerationRequest,
    ): OrchestratorResult<GenerationResponse> {
        val question = request.prompt.lastStudentMessage()
        val evidence = request.prompt.extractEvidence()
        val draft = if (evidence.isEmpty()) {
            if (question.isGreeting()) {
                greetingDraft(request.prompt)
            } else {
                noEvidenceDraft(request.prompt)
            }
        } else {
            sourceDraft(request.prompt, evidence)
        }
        val rawText = json.encodeToString(draft)
        return OrchestratorResult.Success(
            GenerationResponse(
                requestId = request.requestId,
                rawText = rawText,
                finishReason = FinishReason.STOP,
                modelId = modelId,
                usage = TokenUsage(
                    inputTokens = request.prompt.estimatedInputTokens,
                    outputTokens = estimateTokens(rawText),
                    totalTokens = request.prompt.estimatedInputTokens + estimateTokens(rawText),
                ),
                latencyMs = 0,
            ),
        )
    }

    override fun stream(request: GenerationRequest): Flow<GenerationStreamEvent> = flow {
        when (val result = generate(request)) {
            is OrchestratorResult.Success -> {
                emit(GenerationStreamEvent.Delta(result.value.rawText))
                emit(GenerationStreamEvent.Completed(result.value))
            }
            is OrchestratorResult.Failure -> emit(GenerationStreamEvent.Failed(result.error))
        }
    }

    override suspend fun cancel(requestId: RequestId) {
        // Aucun travail asynchrone n'est lancé par ce double.
    }

    private fun greetingDraft(prompt: PromptBundle): DraftDto = DraftDto(
        answer = "Bonjour ! Je suis MWALIMU. Quelle notion veux-tu travailler aujourd'hui ?",
        followUpQuestion = if (prompt.asksFollowUp()) {
            "Quelle notion veux-tu travailler ?"
        } else {
            null
        },
        confidence = "MEDIUM",
    )

    private fun noEvidenceDraft(prompt: PromptBundle): DraftDto = DraftDto(
        answer = "Je n'ai pas trouvé de source vérifiée pour répondre à cette question. " +
            "Reformule-la ou choisis une notion du cours.",
        followUpQuestion = if (prompt.asksFollowUp()) {
            "Quelle notion veux-tu travailler ?"
        } else {
            null
        },
        confidence = "LOW",
    )

    private fun sourceDraft(
        prompt: PromptBundle,
        evidence: List<Evidence>,
    ): DraftDto {
        val first = evidence.first()
        val maxWords = prompt.maxWords()
        val maxSentences = prompt.maxSentences()
        val prefix = if (first.title.isBlank()) "D'après la source : " else "D'après ${first.title} : "
        val prefixWords = prefix.split(Regex("\\s+")).count { word -> word.isNotBlank() }
        val excerpt = first.text
            .replace(Regex("\\s+"), " ")
            .trim()
            .limitSentences(maxSentences - 1)
            .limitWords((maxWords - prefixWords - 8).coerceAtLeast(12))
        val answer = (prefix + excerpt).trim()
        return DraftDto(
            answer = answer,
            steps = emptyList(),
            citations = evidence.take(2).map { item ->
                CitationDto(
                    resourceId = item.resourceId,
                    passageId = item.passageId,
                    quote = null,
                )
            },
            followUpQuestion = if (prompt.asksFollowUp()) {
                "Veux-tu que je te donne un exemple ?"
            } else {
                null
            },
            confidence = "HIGH",
        )
    }

    private fun PromptBundle.lastStudentMessage(): String =
        messages.lastOrNull { message -> message.role == PromptRole.USER }?.content.orEmpty()

    private fun PromptBundle.extractEvidence(): List<Evidence> {
        val evidenceMessage = messages
            .firstOrNull { message -> message.content.trimStart().startsWith(EVIDENCE_HEADER) }
            ?.content
            ?: return emptyList()
        return EVIDENCE_HEADER_LINE.findAll(evidenceMessage)
            .map { match ->
                val start = match.range.first
                val nextStart = EVIDENCE_HEADER_LINE.find(evidenceMessage, match.range.last + 1)
                    ?.range
                    ?.first
                    ?: evidenceMessage.length
                val block = evidenceMessage.substring(start, nextStart)
                Evidence(
                    resourceId = match.groupValues[1],
                    passageId = match.groupValues[2],
                    title = TITLE_LINE.find(block)?.groupValues?.get(1)?.trim().orEmpty(),
                    text = EXCERPT_LINE.find(block)?.groupValues?.get(1)?.trim().orEmpty(),
                )
            }
            .filter { evidence -> evidence.resourceId.isNotBlank() && evidence.text.isNotBlank() }
            .toList()
    }

    private fun PromptBundle.asksFollowUp(): Boolean =
        system.contains("Termine par une question", ignoreCase = true)

    private fun PromptBundle.maxWords(): Int =
        MAX_WORDS.find(system)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(20, 200) ?: 90

    private fun PromptBundle.maxSentences(): Int =
        MAX_SENTENCES.find(system)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 10) ?: 5

    private fun String.isGreeting(): Boolean {
        val normalized = lowercase(Locale.ROOT)
        return listOf("bonjour", "salut", "hello", "merci", "au revoir")
            .any { word -> Regex("(^|\\s)$word(\\s|$|[!?.,])").containsMatchIn(normalized) }
    }

    private fun String.limitSentences(maxSentences: Int): String {
        if (maxSentences <= 0) return ""
        val sentences = split(SENTENCE_BOUNDARY)
            .map { sentence -> sentence.trim() }
            .filter { sentence -> sentence.isNotBlank() }
        return sentences.take(maxSentences).joinToString(" ")
    }

    private fun String.limitWords(maxWords: Int): String {
        val words = split(Regex("\\s+")).filter { word -> word.isNotBlank() }
        if (words.size <= maxWords) return words.joinToString(" ")
        return words.take(maxWords).joinToString(" ").trimEnd('.', ',', ';', ':') + "…"
    }

    private data class Evidence(
        val resourceId: String,
        val passageId: String,
        val title: String,
        val text: String,
    )

    @Serializable
    private data class DraftDto(
        val answer: String,
        val steps: List<String> = emptyList(),
        val citations: List<CitationDto> = emptyList(),
        val followUpQuestion: String? = null,
        val confidence: String = "MEDIUM",
    )

    @Serializable
    private data class CitationDto(
        val resourceId: String,
        val passageId: String? = null,
        val quote: String? = null,
    )

    private fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        return ((text.length + CHARACTERS_PER_TOKEN - 1) / CHARACTERS_PER_TOKEN).coerceAtLeast(1)
    }

    private companion object {
        const val CHARACTERS_PER_TOKEN = 4
        const val DEFAULT_MODEL_ID = "mwalimu-source-demo"
        const val EVIDENCE_HEADER = "PREUVES"
        val EVIDENCE_HEADER_LINE = Regex("\\[P\\d+] resource=(\\S+) passage=(\\S+)")
        val TITLE_LINE = Regex("Titre\\s*:\\s*(.+)")
        val EXCERPT_LINE = Regex("Extrait\\s*:\\s*(.*?)(?=\\n\\n\\[P\\d+]|\\n\\nUtilise|\\z)", RegexOption.DOT_MATCHES_ALL)
        val MAX_WORDS = Regex("(\\d+) mots maximum")
        val MAX_SENTENCES = Regex("(\\d+) phrases maximum")
        val SENTENCE_BOUNDARY = Regex("(?<=[.!?])\\s+")
    }
}
