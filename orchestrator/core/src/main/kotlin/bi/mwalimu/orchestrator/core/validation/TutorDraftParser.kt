package bi.mwalimu.orchestrator.core.validation

import bi.mwalimu.orchestrator.core.common.coreFailure
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.DraftCitation
import bi.mwalimu.orchestrator.model.DraftConfidence
import bi.mwalimu.orchestrator.model.TutorDraft
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

interface TutorDraftParser {
    fun parse(rawText: String): OrchestratorResult<TutorDraft>
}

/**
 * Parse le JSON `tutor-draft-v1` produit par le modèle.
 *
 * Le parseur tolère les clôtures Markdown et les champs inconnus, mais ne
 * corrige pas silencieusement une structure impossible. La validation
 * pédagogique et les citations restent dans [ResponseValidator].
 */
class JsonTutorDraftParser(
    private val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    },
) : TutorDraftParser {

    override fun parse(rawText: String): OrchestratorResult<TutorDraft> {
        val payload = extractJson(rawText)
        if (payload.isBlank()) {
            return coreFailure(
                code = OrchestratorErrorCode.RESPONSE_INVALID,
                debugMessage = "The model returned an empty tutor draft.",
                recommendedAction = RecoveryAction.RETRY,
            )
        }

        return try {
            val dto = json.decodeFromString<TutorDraftDto>(payload)
            OrchestratorResult.Success(
                TutorDraft(
                    answer = dto.answer,
                    steps = dto.steps.map { step -> step.trim() }.filter { step -> step.isNotBlank() },
                    citations = dto.citations.map { citation ->
                        DraftCitation(
                            resourceId = citation.resourceId,
                            passageId = citation.passageId,
                            quote = citation.quote,
                        )
                    },
                    followUpQuestion = dto.followUpQuestion?.takeIf { question -> question.isNotBlank() },
                    confidence = parseConfidence(dto.confidence),
                ),
            )
        } catch (error: Exception) {
            coreFailure(
                code = OrchestratorErrorCode.RESPONSE_INVALID,
                debugMessage = "Invalid tutor draft JSON: ${error.message}",
                recommendedAction = RecoveryAction.RETRY,
            )
        }
    }

    private fun parseConfidence(raw: String?): DraftConfidence {
        if (raw == null) return DraftConfidence.MEDIUM
        return runCatching {
            DraftConfidence.valueOf(raw.trim().uppercase(Locale.ROOT))
        }.getOrDefault(DraftConfidence.MEDIUM)
    }

    private fun extractJson(rawText: String): String {
        val trimmed = rawText.trim()
        val fenced = CODE_FENCE.find(trimmed)?.groupValues?.getOrNull(1)?.trim()
        if (!fenced.isNullOrBlank()) return fenced

        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) {
            trimmed.substring(start, end + 1)
        } else {
            trimmed
        }
    }

    private companion object {
        val CODE_FENCE = Regex(
            pattern = "^```(?:json)?\\s*(.*?)\\s*```$",
            options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
}

@Serializable
private data class TutorDraftDto(
    val answer: String,
    val steps: List<String> = emptyList(),
    val citations: List<DraftCitationDto> = emptyList(),
    val followUpQuestion: String? = null,
    val confidence: String? = null,
)

@Serializable
private data class DraftCitationDto(
    val resourceId: String = "",
    val passageId: String? = null,
    val quote: String? = null,
)
