package bi.mwalimu.orchestrator.core.ai

import bi.mwalimu.orchestrator.core.common.coreFailure
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.GenerationResponse
import bi.mwalimu.orchestrator.model.GenerationStreamEvent
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.spi.AiEnginePort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withTimeoutOrNull

interface AiGateway {
    suspend fun generate(request: GenerationRequest): OrchestratorResult<GenerationResponse>

    fun stream(request: GenerationRequest): Flow<GenerationStreamEvent>
}

/**
 * Passerelle bornée autour de l'AI Engine.
 *
 * - timeout par tentative ;
 * - annulation explicite du moteur en cas de timeout ;
 * - une seule relance par défaut ;
 * - propagation de l'annulation coroutine externe.
 *
 * Le streaming reste un passe-plat pour l'instant ; le contrat public initial
 * est basé sur un tour complet.
 */
class CoroutineAiGateway(
    private val aiEngine: AiEnginePort,
    private val timeoutMillis: Long = 20_000,
    private val maxAttempts: Int = 2,
) : AiGateway {

    init {
        require(timeoutMillis > 0) { "timeoutMillis must be positive" }
        require(maxAttempts >= 1) { "maxAttempts must be at least 1" }
    }

    override suspend fun generate(
        request: GenerationRequest,
    ): OrchestratorResult<GenerationResponse> {
        var attempts = 0
        try {
            while (attempts < maxAttempts) {
                attempts += 1
                val result = withTimeoutOrNull(timeoutMillis) {
                    aiEngine.generate(request)
                }
                if (result != null) {
                    return result
                }
                cancelQuietly(request.requestId)
            }
            return coreFailure(
                code = OrchestratorErrorCode.GENERATION_TIMEOUT,
                debugMessage = "Generation timed out after $attempts attempt(s).",
                recommendedAction = RecoveryAction.RETRY,
            )
        } catch (cancellation: CancellationException) {
            cancelQuietly(request.requestId)
            throw cancellation
        } catch (error: Exception) {
            return coreFailure(
                code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
                debugMessage = error.message ?: "Unexpected AI engine error.",
                recommendedAction = RecoveryAction.RETRY,
            )
        }
    }

    override fun stream(request: GenerationRequest): Flow<GenerationStreamEvent> =
        aiEngine.stream(request)

    private suspend fun cancelQuietly(requestId: RequestId) {
        try {
            aiEngine.cancel(requestId)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // L'annulation est un nettoyage best-effort : ne pas masquer
            // l'erreur initiale de timeout ou d'annulation.
        }
    }
}
