package bi.mwalimu.orchestrator.core.ai

import bi.mwalimu.orchestrator.core.failureOrFail
import bi.mwalimu.orchestrator.core.valueOrFail
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.testing.FakeAiEnginePort
import bi.mwalimu.orchestrator.testing.NeutralFixtures
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiGatewayTest {

    private val request = GenerationRequest(
        requestId = NeutralFixtures.requestId,
        prompt = NeutralFixtures.prompt,
        locale = NeutralFixtures.language,
    )

    @Test
    fun `returns a successful generation`() = runTest {
        val engine = FakeAiEnginePort()
        val gateway = CoroutineAiGateway(engine, timeoutMillis = 1_000, maxAttempts = 1)

        val response = gateway.generate(request).valueOrFail()

        assertEquals(NeutralFixtures.requestId, response.requestId)
        assertEquals(1, engine.generateCalls)
        assertTrue(engine.cancelledRequestIds.isEmpty())
    }

    @Test
    fun `cancels the engine and fails after a timeout`() = runTest {
        val engine = FakeAiEnginePort(delayMillis = 10_000)
        val gateway = CoroutineAiGateway(engine, timeoutMillis = 100, maxAttempts = 1)

        val error = gateway.generate(request).failureOrFail()

        assertEquals(OrchestratorErrorCode.GENERATION_TIMEOUT, error.code)
        assertEquals(1, engine.generateCalls)
        assertEquals(listOf(NeutralFixtures.requestId), engine.cancelledRequestIds)
    }

    @Test
    fun `retries once after a timeout`() = runTest {
        val engine = FakeAiEnginePort(delayMillis = 10_000)
        val gateway = CoroutineAiGateway(engine, timeoutMillis = 100, maxAttempts = 2)

        val error = gateway.generate(request).failureOrFail()

        assertEquals(OrchestratorErrorCode.GENERATION_TIMEOUT, error.code)
        assertEquals(2, engine.generateCalls)
        assertEquals(2, engine.cancelledRequestIds.size)
    }

    @Test
    fun `propagates external cancellation and cancels the engine`() = runTest {
        val engine = FakeAiEnginePort(delayMillis = 10_000)
        val gateway = CoroutineAiGateway(engine, timeoutMillis = 100_000, maxAttempts = 1)

        val job = launch { gateway.generate(request) }
        testScheduler.runCurrent()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertEquals(listOf(NeutralFixtures.requestId), engine.cancelledRequestIds)
    }

    @Test
    fun `propagates a structured AI engine failure without retrying`() = runTest {
        val engine = FakeAiEnginePort(
            error = OrchestratorError(
                code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
                recoverable = true,
                userMessageKey = "error.ai_engine_unavailable",
            ),
        )
        val gateway = CoroutineAiGateway(engine, timeoutMillis = 1_000, maxAttempts = 2)

        val error = gateway.generate(request).failureOrFail()

        assertEquals(OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE, error.code)
        assertEquals(1, engine.generateCalls)
        assertTrue(engine.cancelledRequestIds.isEmpty())
    }
}
