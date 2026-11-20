package bi.mwalimu.orchestrator.testing

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.AiCapabilities
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.GenerationResponse
import bi.mwalimu.orchestrator.model.GenerationStreamEvent
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.TokenUsage
import bi.mwalimu.orchestrator.model.FinishReason
import bi.mwalimu.orchestrator.spi.AiEnginePort
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class FakeAiEnginePort(
    var response: GenerationResponse = GenerationResponse(
        requestId = NeutralFixtures.requestId,
        rawText = "Voici une réponse neutre de démonstration.",
        finishReason = FinishReason.STOP,
        modelId = "fake-local-model",
        usage = TokenUsage(inputTokens = 40, outputTokens = 12, totalTokens = 52),
        latencyMs = 25,
    ),
    var error: OrchestratorError? = null,
    var delayMillis: Long = 0,
) : AiEnginePort {

    var lastRequest: GenerationRequest? = null
        private set
    var generateCalls: Int = 0
        private set
    var cancelledRequestId: RequestId? = null
        private set
    val cancelledRequestIds: MutableList<RequestId> = mutableListOf()

    override suspend fun capabilities(): OrchestratorResult<AiCapabilities> =
        OrchestratorResult.Success(
            AiCapabilities(
                modelId = "fake-local-model",
                contextWindowTokens = 4_096,
                maxOutputTokens = 512,
                supportedLanguages = setOf(NeutralFixtures.language),
                supportsJsonMode = true,
                supportsStreaming = true,
            ),
        )

    override suspend fun generate(request: GenerationRequest): OrchestratorResult<GenerationResponse> {
        lastRequest = request
        generateCalls += 1
        if (delayMillis > 0) {
            delay(delayMillis)
        }
        val failure = error
        return if (failure != null) {
            OrchestratorResult.Failure(failure)
        } else {
            OrchestratorResult.Success(response.copy(requestId = request.requestId))
        }
    }

    override fun stream(request: GenerationRequest): Flow<GenerationStreamEvent> = flow {
        lastRequest = request
        val failure = error
        if (failure != null) {
            emit(GenerationStreamEvent.Failed(failure))
            return@flow
        }
        emit(GenerationStreamEvent.Delta("Voici "))
        emit(GenerationStreamEvent.Delta("une réponse."))
        emit(GenerationStreamEvent.Completed(response.copy(requestId = request.requestId)))
    }

    override suspend fun cancel(requestId: RequestId) {
        cancelledRequestId = requestId
        cancelledRequestIds += requestId
    }
}
