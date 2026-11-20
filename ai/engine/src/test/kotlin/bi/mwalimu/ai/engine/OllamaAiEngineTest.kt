package bi.mwalimu.ai.engine

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.PromptBundle
import bi.mwalimu.orchestrator.model.PromptMessage
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.ResponseFormat
import bi.mwalimu.orchestrator.model.TutorDraftContract
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicReference

class OllamaAiEngineTest {

    private lateinit var server: HttpServer
    private val lastRequest = AtomicReference<String>()
    private var responseStatus = 200
    private var responseBody = ""

    @Before
    fun startServer() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/chat") { exchange ->
            lastRequest.set(
                exchange.requestBody
                    .bufferedReader(StandardCharsets.UTF_8)
                    .use { reader -> reader.readText() },
            )
            val bytes = responseBody.toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(responseStatus, bytes.size.toLong())
            exchange.responseBody.use { body -> body.write(bytes) }
        }
        server.start()
    }

    @After
    fun stopServer() {
        server.stop(0)
    }

    @Test
    fun `sends tutor contract and constrains citations to evidence`() = runTest {
        responseBody = ollamaResponse(
            content = """
                {"answer":"Réponse de test.","steps":[],"citations":[{"resourceId":"RES-1","passageId":"PASS-1","quote":null}],"followUpQuestion":"Peux-tu reformuler ?","confidence":"HIGH"}
            """.trimIndent(),
        )

        val result = success(engine().generate(requestWithEvidence()))

        val draft = Json.parseToJsonElement(result.rawText).jsonObject
        assertEquals("Réponse de test.", draft["answer"]!!.jsonPrimitive.content)
        assertEquals("test-model", result.modelId)
        assertEquals(42, result.usage.inputTokens)
        assertEquals(7, result.usage.outputTokens)
        assertEquals(12L, result.latencyMs)

        val request = Json.parseToJsonElement(lastRequest.get()).jsonObject
        assertEquals("test-model", request["model"]!!.jsonPrimitive.content)
        assertFalse(request["stream"]!!.jsonPrimitive.content.toBoolean())

        val citationSchema = request["format"]!!
            .jsonObject["properties"]!!
            .jsonObject["citations"]!!
            .jsonObject
        assertEquals(1, citationSchema["minItems"]!!.jsonPrimitive.content.toInt())
        assertEquals(1, citationSchema["maxItems"]!!.jsonPrimitive.content.toInt())
        val firstCitation = citationSchema["items"]!!
            .jsonObject["oneOf"]!!
            .jsonArray
            .first()
            .jsonObject["properties"]!!
            .jsonObject
        assertEquals("RES-1", firstCitation["resourceId"]!!.jsonObject["const"]!!.jsonPrimitive.content)
        assertEquals("PASS-1", firstCitation["passageId"]!!.jsonObject["const"]!!.jsonPrimitive.content)
        val required = request["format"]!!.jsonObject["required"]!!.jsonArray
            .map { element -> element.jsonPrimitive.content }
        assertTrue(required.contains("citations"))
        assertTrue(required.contains("followUpQuestion"))

        val messages = request["messages"]!!.jsonArray
        assertTrue(messages.first().jsonObject["content"]!!.jsonPrimitive.content.contains("PREUVES"))
        assertTrue(messages.first().jsonObject["content"]!!.jsonPrimitive.content.contains("MWALIMU"))
        assertTrue(messages.last().jsonObject["content"]!!.jsonPrimitive.content.contains("Explique"))
    }

    @Test
    fun `forbids citations when no evidence is available`() = runTest {
        responseBody = ollamaResponse(
            content = """
                {"answer":"Je n'ai pas de source.","citations":[],"confidence":"LOW"}
            """.trimIndent(),
        )

        success(engine().generate(requestWithoutEvidence()))

        val citationSchema = Json.parseToJsonElement(lastRequest.get())
            .jsonObject["format"]!!
            .jsonObject["properties"]!!
            .jsonObject["citations"]!!
            .jsonObject
        assertEquals(0, citationSchema["maxItems"]!!.jsonPrimitive.content.toInt())
    }

    @Test
    fun `maps an unreachable Ollama server to AI_ENGINE_UNAVAILABLE`() = runTest {
        responseStatus = 503
        responseBody = """{"error":"model is loading"}"""

        val error = failure(engine().generate(requestWithEvidence()))

        assertEquals(OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE, error.code)
        assertTrue(error.recoverable)
    }

    @Test
    fun `maps an empty completion to RESPONSE_INVALID`() = runTest {
        responseBody = """
            {"model":"test-model","message":{"role":"assistant","content":""},"done":true,"done_reason":"stop"}
        """.trimIndent()

        val error = failure(engine().generate(requestWithEvidence()))

        assertEquals(OrchestratorErrorCode.RESPONSE_INVALID, error.code)
    }

    @Test
    fun `real local qwen produces a citable tutor draft`() = runTest {
        assumeTrue("Set MWALIMU_QWEN_TEST=1 to run the real Ollama test.", System.getenv("MWALIMU_QWEN_TEST") == "1")
        val engine = OllamaAiEngine(
            baseUrl = System.getenv("MWALIMU_QWEN_URL") ?: "http://127.0.0.1:11434",
            modelId = System.getenv("MWALIMU_QWEN_MODEL") ?: "qwen2.5-0.5b-q4km:latest",
        )

        val response = success(engine.generate(realRequest()))
        val payload = Json.parseToJsonElement(response.rawText).jsonObject
        val answer = payload["answer"]!!.jsonPrimitive.content
        val citations = payload["citations"]!!.jsonArray

        assertTrue(answer.isNotBlank())
        assertEquals(1, citations.size)
        val citation = citations.first().jsonObject
        assertEquals("RES-1", citation["resourceId"]!!.jsonPrimitive.content)
        assertEquals("PASS-1", citation["passageId"]!!.jsonPrimitive.content)
        assertTrue(payload["followUpQuestion"]!!.jsonPrimitive.content.isNotBlank())
        println("Qwen draft: ${response.rawText}")
    }

    private fun engine() = OllamaAiEngine(
        baseUrl = "http://127.0.0.1:${server.address.port}",
        modelId = "test-model",
    )

    private fun requestWithEvidence() = GenerationRequest(
        requestId = RequestId("request-1"),
        prompt = PromptBundle(
            system = "Tu es MWALIMU. Réponds uniquement à partir des preuves. " +
                "Termine par une question courte pour vérifier la compréhension. " +
                TutorDraftContract.promptInstruction,
            messages = listOf(
                PromptMessage(
                    PromptRole.SYSTEM,
                    """
                        PREUVES
                        [P1] resource=RES-1 passage=PASS-1
                        Titre : Les fractions
                        Extrait : Une fraction représente une part d'un tout.
                    """.trimIndent(),
                ),
                PromptMessage(PromptRole.USER, "Explique les fractions."),
            ),
            responseFormat = ResponseFormat.Json(TutorDraftContract.SCHEMA_ID),
            templateId = "test",
            templateVersion = "1",
        ),
        locale = LanguageCode.FRENCH,
    )

    private fun requestWithoutEvidence() = GenerationRequest(
        requestId = RequestId("request-2"),
        prompt = PromptBundle(
            system = "Tu es MWALIMU. Aucune preuve n'est disponible.",
            messages = listOf(
                PromptMessage(PromptRole.USER, "Explique les fractions."),
            ),
            responseFormat = ResponseFormat.Json(TutorDraftContract.SCHEMA_ID),
            templateId = "test",
            templateVersion = "1",
        ),
        locale = LanguageCode.FRENCH,
    )

    private fun realRequest() = requestWithEvidence().copy(
        requestId = RequestId("request-real-qwen"),
    )

    private fun ollamaResponse(
        content: String,
        doneReason: String = "stop",
    ): String = buildJsonObject {
        put("model", "test-model")
        putJsonObject("message") {
            put("role", "assistant")
            put("content", content)
        }
        put("done", true)
        put("done_reason", doneReason)
        put("prompt_eval_count", 42)
        put("eval_count", 7)
        put("total_duration", 12_000_000L)
    }.toString()

    private fun <T> success(result: OrchestratorResult<T>): T = when (result) {
        is OrchestratorResult.Success -> result.value
        is OrchestratorResult.Failure -> throw AssertionError(
            "Expected success, got ${result.error.code}: ${result.error.debugMessage}",
        )
    }

    private fun failure(result: OrchestratorResult<*>): OrchestratorError = when (result) {
        is OrchestratorResult.Success -> throw AssertionError("Expected failure, got success")
        is OrchestratorResult.Failure -> result.error
    }
}
