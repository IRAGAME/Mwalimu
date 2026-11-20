package bi.mwalimu.orchestrator.spi

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.AiCapabilities
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.GenerationResponse
import bi.mwalimu.orchestrator.model.GenerationStreamEvent
import bi.mwalimu.orchestrator.model.RequestId
import kotlinx.coroutines.flow.Flow

/**
 * Contrat indépendant du moteur IA concret.
 *
 * L'implémentation peut utiliser llama.cpp, un autre runtime local ou un
 * moteur simulé. L'Orchestrateur ne connaît que ce contrat.
 */
interface AiEnginePort {
    suspend fun capabilities(): OrchestratorResult<AiCapabilities>

    suspend fun generate(request: GenerationRequest): OrchestratorResult<GenerationResponse>

    fun stream(request: GenerationRequest): Flow<GenerationStreamEvent>

    suspend fun cancel(requestId: RequestId)
}
