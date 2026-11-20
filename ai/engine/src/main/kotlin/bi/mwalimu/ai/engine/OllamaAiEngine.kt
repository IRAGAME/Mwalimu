package bi.mwalimu.ai.engine

import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.AiCapabilities
import bi.mwalimu.orchestrator.model.FinishReason
import bi.mwalimu.orchestrator.model.GenerationRequest
import bi.mwalimu.orchestrator.model.GenerationResponse
import bi.mwalimu.orchestrator.model.GenerationStreamEvent
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.PromptBundle
import bi.mwalimu.orchestrator.model.PromptMessage
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.TokenUsage
import bi.mwalimu.orchestrator.model.TutorDraftContract
import bi.mwalimu.orchestrator.spi.AiEnginePort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

/**
 * Adaptateur de test pour un modèle Qwen exécuté par Ollama sur la machine.
 *
 * Ce moteur parle à l'API locale `/api/chat` d'Ollama. Il ne dépend pas
 * d'Internet : l'application Android utilise `adb reverse` pour joindre le
 * serveur Ollama de la machine hôte via `http://localhost:11434`.
 *
 * Le contrat de sortie reste `tutor-draft-v1`. Pour compenser la petite taille
 * du modèle de test, le schéma envoyé à Ollama est resserré dynamiquement :
 * les citations autorisées sont limitées aux identifiants réellement présents
 * dans les preuves, et `quote` est forcé à `null`. C'est une contrainte de
 * génération, pas une modification du contrat de validation.
 */
class OllamaAiEngine(
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val modelId: String = DEFAULT_MODEL_ID,
    private val contextWindowTokens: Int = DEFAULT_CONTEXT_WINDOW,
    private val connectTimeoutMillis: Int = DEFAULT_CONNECT_TIMEOUT_MILLIS,
    private val readTimeoutMillis: Int = DEFAULT_READ_TIMEOUT_MILLIS,
) : AiEnginePort {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
    private val schema = TutorDraftSchema.loadBaseSchema()
    private val endpoint = baseUrl.trimEnd('/') + "/api/chat"
    private val activeConnections = ConcurrentHashMap<String, HttpURLConnection>()

    override suspend fun capabilities(): OrchestratorResult<AiCapabilities> =
        OrchestratorResult.Success(
            AiCapabilities(
                modelId = modelId,
                contextWindowTokens = contextWindowTokens,
                maxOutputTokens = TutorDraftSchema.MAX_OUTPUT_TOKENS,
                supportedLanguages = setOf(LanguageCode.FRENCH),
                supportsJsonMode = true,
                supportsStreaming = true,
                supportedResponseSchemas = setOf(TutorDraftContract.SCHEMA_ID),
            ),
        )

    override suspend fun generate(
        request: GenerationRequest,
    ): OrchestratorResult<GenerationResponse> = withContext(Dispatchers.IO) {
        val connection = try {
            openConnection(request.requestId)
        } catch (error: IOException) {
            return@withContext failure(
                code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
                message = "Impossible de joindre Ollama à $endpoint : ${error.message}",
                action = RecoveryAction.FALLBACK_TO_SOURCE,
            )
        }

        try {
            val body = buildRequestBody(request)
            connection.outputStream.use { output ->
                output.write(body.toByteArray(StandardCharsets.UTF_8))
            }

            val status = connection.responseCode
            val responseText = readResponseText(connection, status)
            if (status !in 200..299) {
                return@withContext failure(
                    code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
                    message = "Ollama a répondu HTTP $status : ${responseText.take(MAX_ERROR_CHARS)}",
                    action = RecoveryAction.FALLBACK_TO_SOURCE,
                )
            }

            val response = try {
                json.decodeFromString<OllamaChatResponse>(responseText)
            } catch (error: Exception) {
                return@withContext failure(
                    code = OrchestratorErrorCode.RESPONSE_INVALID,
                    message = "Réponse Ollama illisible : ${error.message}",
                    action = RecoveryAction.RETRY,
                )
            }

            if (!response.error.isNullOrBlank()) {
                return@withContext failure(
                    code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
                    message = "Ollama : ${response.error.take(MAX_ERROR_CHARS)}",
                    action = RecoveryAction.FALLBACK_TO_SOURCE,
                )
            }

            val content = response.message?.content
            if (content.isNullOrBlank()) {
                return@withContext failure(
                    code = OrchestratorErrorCode.RESPONSE_INVALID,
                    message = "Ollama a renvoyé un contenu vide.",
                    action = RecoveryAction.RETRY,
                )
            }

            OrchestratorResult.Success(
                GenerationResponse(
                    requestId = request.requestId,
                    rawText = content,
                    finishReason = finishReason(response.doneReason),
                    modelId = response.model ?: modelId,
                    usage = TokenUsage(
                        inputTokens = response.promptEvalCount,
                        outputTokens = response.evalCount,
                        totalTokens = response.promptEvalCount + response.evalCount,
                    ),
                    latencyMs = response.totalDurationNanos / NANOS_PER_MILLI,
                ),
            )
        } catch (timeout: SocketTimeoutException) {
            failure(
                code = OrchestratorErrorCode.GENERATION_TIMEOUT,
                message = "Ollama n'a pas répondu dans le délai imparti.",
                action = RecoveryAction.RETRY,
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: IOException) {
            failure(
                code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
                message = "Erreur d'entrée/sortie avec Ollama : ${error.message}",
                action = RecoveryAction.FALLBACK_TO_SOURCE,
            )
        } catch (error: Exception) {
            failure(
                code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
                message = "Erreur inattendue du moteur Ollama : ${error.message}",
                action = RecoveryAction.FALLBACK_TO_SOURCE,
            )
        } finally {
            activeConnections.remove(request.requestId.value)
            connection.disconnect()
        }
    }

    /**
     * Streaming volontairement simple pour ce premier branchement : le tour est
     * généré en une fois, puis exposé comme un unique delta suivi du résultat.
     * Le contrat public reste compatible avec un vrai streaming ultérieur.
     */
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
        activeConnections.remove(requestId.value)?.disconnect()
    }

    private fun openConnection(requestId: RequestId): HttpURLConnection {
        val connection = URL(endpoint).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.instanceFollowRedirects = false
        connection.connectTimeout = connectTimeoutMillis
        connection.readTimeout = readTimeoutMillis
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        connection.setRequestProperty("Accept", "application/json")
        activeConnections[requestId.value] = connection
        return connection
    }

    private fun buildRequestBody(request: GenerationRequest): String {
        val prompt = request.prompt
        val evidence = TutorDraftSchema.evidenceIds(prompt)
        val body = OllamaChatRequest(
            model = modelId,
            messages = buildMessages(prompt),
            stream = false,
            format = TutorDraftSchema.constrain(
                baseSchema = schema,
                evidence = evidence,
                requiresFollowUp = TutorDraftSchema.requiresFollowUp(prompt),
            ),
            options = OllamaOptions(
                numCtx = contextWindowTokens,
                numPredict = request.parameters.maxOutputTokens.coerceIn(
                    TutorDraftSchema.MIN_OUTPUT_TOKENS,
                    TutorDraftSchema.MAX_OUTPUT_TOKENS,
                ),
                temperature = request.parameters.temperature,
                topP = request.parameters.topP,
                stop = request.parameters.stopSequences.takeIf { sequences -> sequences.isNotEmpty() },
            ),
        )
        return json.encodeToString(body)
    }

    private fun buildMessages(prompt: PromptBundle): List<OllamaMessage> {
        val systemParts = buildList {
            add(prompt.system)
            prompt.messages
                .filter { message -> message.role == PromptRole.SYSTEM }
                .forEach { message -> add(message.content) }
        }.filter { part -> part.isNotBlank() }

        val messages = mutableListOf<OllamaMessage>()
        if (systemParts.isNotEmpty()) {
            messages += OllamaMessage(
                role = "system",
                content = systemParts.joinToString("\n\n"),
            )
        }
        prompt.messages
            .filter { message -> message.role != PromptRole.SYSTEM }
            .forEach { message ->
                messages += OllamaMessage(
                    role = when (message.role) {
                        PromptRole.USER -> "user"
                        PromptRole.ASSISTANT -> "assistant"
                        PromptRole.SYSTEM -> "system"
                    },
                    content = message.content,
                )
            }
        return messages
    }

    private fun readResponseText(connection: HttpURLConnection, status: Int): String {
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        return stream?.bufferedReader(StandardCharsets.UTF_8)?.use { reader -> reader.readText() }.orEmpty()
    }

    private fun finishReason(raw: String?): FinishReason = when (raw?.lowercase()) {
        "stop" -> FinishReason.STOP
        "length" -> FinishReason.LENGTH
        null -> FinishReason.UNKNOWN
        else -> FinishReason.UNKNOWN
    }

    private fun failure(
        code: OrchestratorErrorCode,
        message: String,
        action: RecoveryAction,
    ): OrchestratorResult.Failure = OrchestratorResult.Failure(
        OrchestratorError(
            code = code,
            recoverable = true,
            userMessageKey = "error.${code.name.lowercase()}",
            recommendedAction = action,
            debugMessage = message,
        ),
    )

    @Serializable
    private data class OllamaChatRequest(
        val model: String,
        val messages: List<OllamaMessage>,
        val stream: Boolean,
        val format: JsonObject? = null,
        val options: OllamaOptions,
    )

    @Serializable
    private data class OllamaMessage(
        val role: String,
        val content: String,
    )

    @Serializable
    private data class OllamaOptions(
        @SerialName("num_ctx") val numCtx: Int,
        @SerialName("num_predict") val numPredict: Int,
        val temperature: Double,
        @SerialName("top_p") val topP: Double,
        val stop: List<String>? = null,
    )

    @Serializable
    private data class OllamaChatResponse(
        val model: String? = null,
        val message: OllamaMessage? = null,
        val done: Boolean = false,
        @SerialName("done_reason") val doneReason: String? = null,
        @SerialName("prompt_eval_count") val promptEvalCount: Int = 0,
        @SerialName("eval_count") val evalCount: Int = 0,
        @SerialName("total_duration") val totalDurationNanos: Long = 0,
        val error: String? = null,
    )

    private companion object {
        const val DEFAULT_BASE_URL = "http://localhost:11434"
        const val DEFAULT_MODEL_ID = "qwen2.5-0.5b-q4km:latest"
        const val DEFAULT_CONTEXT_WINDOW = 4_096
        const val DEFAULT_CONNECT_TIMEOUT_MILLIS = 5_000
        const val DEFAULT_READ_TIMEOUT_MILLIS = 180_000
        const val MAX_ERROR_CHARS = 500
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
