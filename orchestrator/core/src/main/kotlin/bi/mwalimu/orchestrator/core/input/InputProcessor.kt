package bi.mwalimu.orchestrator.core.input

import bi.mwalimu.orchestrator.core.common.TextNormalizer
import bi.mwalimu.orchestrator.core.common.TokenEstimator
import bi.mwalimu.orchestrator.core.common.coreFailure
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.NormalizedInput
import bi.mwalimu.orchestrator.model.StudentInput

interface InputProcessor {
    suspend fun process(input: StudentInput): OrchestratorResult<NormalizedInput>
}

/**
 * Normalisation déterministe, sans STT ni modèle.
 *
 * Le futur adaptateur STT fournit déjà une transcription dans `StudentInput`.
 * Ce composant ne fait que nettoyer le texte et calculer des métadonnées.
 */
class DeterministicInputProcessor : InputProcessor {

    override suspend fun process(input: StudentInput): OrchestratorResult<NormalizedInput> {
        val normalizedContent = TextNormalizer.normalize(input.content)
        if (normalizedContent.isBlank()) {
            return coreFailure(
                code = OrchestratorErrorCode.INVALID_REQUEST,
                debugMessage = "Student input is blank after normalization.",
                recommendedAction = RecoveryAction.ASK_CLARIFICATION,
            )
        }

        return OrchestratorResult.Success(
            NormalizedInput(
                inputId = input.inputId,
                studentId = input.studentId,
                sessionId = input.sessionId,
                type = input.type,
                originalContent = input.content,
                normalizedContent = normalizedContent,
                language = input.language,
                recognitionConfidence = input.recognitionConfidence,
                isCommand = TextNormalizer.isCommand(normalizedContent),
                estimatedTokens = TokenEstimator.estimate(normalizedContent),
            ),
        )
    }
}
