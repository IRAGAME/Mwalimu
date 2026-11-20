package bi.mwalimu.ai.android

import android.content.Context
import android.util.Log
import bi.mwalimu.ai.engine.TutorDraftSchema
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
import bi.mwalimu.orchestrator.model.PromptRole
import bi.mwalimu.orchestrator.model.RequestId
import bi.mwalimu.orchestrator.model.TokenUsage
import bi.mwalimu.orchestrator.model.TutorDraftContract
import bi.mwalimu.orchestrator.spi.AiEnginePort
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import net.ladenthin.llama.LlamaModel
import net.ladenthin.llama.parameters.ChatRequest
import net.ladenthin.llama.parameters.ModelParameters
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * Moteur IA embarqué dans l'APK : un GGUF local (Qwen 2.5 0.5B ou Bonsai 2 2B).
 *
 * Le modèle GGUF est livré dans les assets. Au premier usage, il est copié
 * dans le stockage privé de l'application, puis chargé par llama.cpp via
 * l'AAR `llama-android`. Aucun serveur, réseau ou `adb reverse` n'est requis.
 *
 * Les contraintes de génération (`tutor-draft-v1`, longueurs, citations)
 * restent identiques à celles du moteur Ollama. L'Orchestrateur garde la
 * validation et le fallback déterministe.
 */
class OnDeviceAiEngine(
    context: Context,
    modelSpecs: List<OnDeviceModelSpec> = listOf(OnDeviceModels.QWEN_2_5_0_5B),
    private val threads: Int = defaultThreads(),
) : AiEnginePort, AutoCloseable {

    constructor(
        context: Context,
        modelSpec: OnDeviceModelSpec,
        threads: Int = defaultThreads(),
    ) : this(context, listOf(modelSpec), threads)

    private val appContext = context.applicationContext
    private val baseSchema = TutorDraftSchema.loadBaseSchema()
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private val modelMutex = Mutex()
    private val generationMutex = Mutex()
    private val candidates = modelSpecs.ifEmpty {
        listOf(OnDeviceModels.QWEN_2_5_0_5B)
    }
    @Volatile
    private var activeSpec: OnDeviceModelSpec? = null
    private var model: LlamaModel? = null
    private val cancelledRequests = ConcurrentHashMap.newKeySet<String>()

    /**
     * Modèle effectivement chargé. Avant `prepare()`, renvoie le premier
     * candidat ; après un échec du premier candidat, renvoie le modèle de
     * secours effectivement chargé.
     */
    val modelSpec: OnDeviceModelSpec
        get() = activeSpec ?: candidates.first()

    /**
     * Prépare le modèle en arrière-plan au démarrage de l'application :
     * copie de l'asset et chargement natif. Une erreur ne bloque pas l'UI :
     * l'Orchestrateur pourra toujours utiliser son fallback source.
     */
    suspend fun prepare(): OrchestratorResult<Unit> = withContext(Dispatchers.IO) {
        try {
            ensureModel()
            OrchestratorResult.Success(Unit)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            Log.e(TAG, "Préparation du modèle local impossible", error)
            failure(
                code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
                message = "Impossible de préparer le modèle local : ${error.message}",
                action = RecoveryAction.FALLBACK_TO_SOURCE,
            )
        }
    }

    override suspend fun capabilities(): OrchestratorResult<AiCapabilities> =
        OrchestratorResult.Success(
            AiCapabilities(
                modelId = modelSpec.id,
                contextWindowTokens = modelSpec.contextWindowTokens,
                maxOutputTokens = modelSpec.maxOutputTokens,
                supportedLanguages = setOf(LanguageCode.FRENCH),
                supportsJsonMode = true,
                supportsStreaming = false,
                supportedResponseSchemas = setOf(TutorDraftContract.SCHEMA_ID),
            ),
        )

    override suspend fun generate(
        request: GenerationRequest,
    ): OrchestratorResult<GenerationResponse> = withContext(Dispatchers.IO) {
        val requestId = request.requestId.value
        if (cancelledRequests.remove(requestId)) {
            return@withContext cancelledFailure()
        }

        try {
            val loadedModel = ensureModel()
            val evidence = TutorDraftSchema.evidenceIds(request.prompt)
            val requiresFollowUp = TutorDraftSchema.requiresFollowUp(request.prompt)
            val startedAt = System.nanoTime()
            val response = generationMutex.withLock {
                if (cancelledRequests.contains(requestId)) {
                    return@withLock null
                }
                loadedModel.chat(buildChatRequest(request, requiresFollowUp))
            }
            if (response == null) {
                cancelledRequests.remove(requestId)
                return@withContext cancelledFailure()
            }

            if (cancelledRequests.remove(requestId)) {
                return@withContext cancelledFailure()
            }

            val content = response.firstContent.trim()
            if (content.isBlank()) {
                return@withContext failure(
                    code = OrchestratorErrorCode.RESPONSE_INVALID,
                    message = "Le modèle local a renvoyé un contenu vide.",
                    action = RecoveryAction.RETRY,
                )
            }
            val completedDraft = completeDraft(
                rawText = content,
                evidence = evidence,
                requiresFollowUp = requiresFollowUp,
            )
            if (completedDraft == null) {
                return@withContext failure(
                    code = OrchestratorErrorCode.RESPONSE_INVALID,
                    message = "Le modèle local n'a pas renvoyé un objet {answer} lisible.",
                    action = RecoveryAction.RETRY,
                )
            }

            val elapsedMs = (System.nanoTime() - startedAt) / NANOS_PER_MILLI
            val usage = response.usage
            val choice = response.choices.firstOrNull()
            Log.i(
                TAG,
                "Réponse locale générée en ${elapsedMs}ms " +
                    "(prompt=${usage.promptTokens}, output=${usage.completionTokens}).",
            )
            OrchestratorResult.Success(
                GenerationResponse(
                    requestId = request.requestId,
                    rawText = completedDraft,
                    finishReason = finishReason(choice?.finishReason),
                    modelId = modelSpec.id,
                    usage = TokenUsage(
                        inputTokens = usage.promptTokens.toInt(),
                        outputTokens = usage.completionTokens.toInt(),
                        totalTokens = usage.totalTokens.toInt(),
                    ),
                    latencyMs = elapsedMs,
                ),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            Log.e(TAG, "Génération locale impossible", error)
            failure(
                code = OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
                message = "Erreur du moteur local llama.cpp : ${error.message}",
                action = RecoveryAction.FALLBACK_TO_SOURCE,
            )
        }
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

    /**
     * Le chat natif de l'AAR ne prend pas de jeton d'annulation. On marque la
     * requête pour ignorer son résultat ; le fallback de l'Orchestrateur reste
     * la protection principale en cas de dépassement de délai.
     */
    override suspend fun cancel(requestId: RequestId) {
        cancelledRequests += requestId.value
    }

    override fun close() {
        model?.close()
        model = null
        activeSpec = null
    }

    private suspend fun ensureModel(): LlamaModel = modelMutex.withLock {
        model?.let { loaded -> return@withLock loaded }

        var lastError: Throwable? = null
        for (spec in candidates) {
            try {
                val loaded = loadModel(spec)
                activeSpec = spec
                model = loaded
                return@withLock loaded
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Throwable) {
                lastError = error
                Log.e(TAG, "Chargement du modèle ${spec.id} impossible", error)
                if (candidates.size > 1) {
                    Log.w(TAG, "Tentative avec le modèle suivant.")
                }
            }
        }

        throw IllegalStateException(
            "Aucun modèle local n'a pu être chargé " +
                "(${candidates.joinToString { spec -> spec.id }}).",
            lastError,
        )
    }

    private fun loadModel(spec: OnDeviceModelSpec): LlamaModel {
        val modelFile = installModelAsset(spec)
        val parameters = ModelParameters()
            .setModel(modelFile.absolutePath)
            .setCtxSize(spec.contextWindowTokens)
            .setBatchSize(MODEL_BATCH_SIZE)
            .setGpuLayers(0)
            .setThreads(threads)
            .setThreadsBatch(threads)
            .setParallel(1)
            .setOffline(true)
            .setSeed(DEFAULT_SEED.toLong())

        val loaded = try {
            LlamaModel(parameters)
        } catch (error: Throwable) {
            throw IllegalStateException(
                "Chargement llama.cpp impossible depuis ${modelFile.absolutePath}",
                error,
            )
        }
        Log.i(
            TAG,
            "Modèle local chargé : ${spec.id} (${modelFile.length()} octets, " +
                "ctx=${spec.contextWindowTokens}, threads=$threads).",
        )
        return loaded
    }

    private fun buildChatRequest(
        request: GenerationRequest,
        requiresFollowUp: Boolean,
    ): ChatRequest {
        val prompt = answerOnlyPrompt(request.prompt, requiresFollowUp)
        val systemParts = buildList {
            add(prompt.system)
            prompt.messages
                .filter { message -> message.role == PromptRole.SYSTEM }
                .forEach { message -> add(message.content) }
        }.filter { part -> part.isNotBlank() }

        var chat = ChatRequest.empty()
        if (systemParts.isNotEmpty()) {
            chat = chat.appendMessage("system", systemParts.joinToString("\n\n"))
        }
        prompt.messages
            .filter { message -> message.role != PromptRole.SYSTEM }
            .forEach { message ->
                chat = chat.appendMessage(
                    when (message.role) {
                        PromptRole.USER -> "user"
                        PromptRole.ASSISTANT -> "assistant"
                        PromptRole.SYSTEM -> "system"
                    },
                    message.content,
                )
            }

        val schema = TutorDraftSchema.answerOnly(
            baseSchema = baseSchema,
            requiresFollowUp = requiresFollowUp,
        )
        val maxOutputTokens = request.parameters.maxOutputTokens.coerceIn(
            TutorDraftSchema.MIN_OUTPUT_TOKENS,
            modelSpec.maxOutputTokens,
        )
        val stopSequences = request.parameters.stopSequences
        val sampling = modelSpec.sampling

        return chat.withInferenceCustomizer { parameters ->
            var configured = parameters
                .withJsonSchema(schema.toString())
                .withNPredict(maxOutputTokens)
                .withTopK(sampling.topK)
                .withRepeatPenalty(sampling.repeatPenalty)
                .withSeed(DEFAULT_SEED)
                .withCachePrompt(true)

            configured = if (sampling.useRequestTemperature) {
                configured
                    .withTemperature(request.parameters.temperature.toFloat())
                    .withTopP(request.parameters.topP.toFloat())
            } else {
                configured
                    .withTemperature(sampling.temperature.toFloat())
                    .withTopP(sampling.topP.toFloat())
            }
            sampling.repeatLastN?.let { configured = configured.withRepeatLastN(it) }
            sampling.presencePenalty?.let { configured = configured.withPresencePenalty(it) }

            modelSpec.enableThinking?.let { enabled ->
                // `withReasoningFormat(NONE)` combiné à `withJsonSchema` fait
                // échouer l'initialisation des samplers dans llama-android
                // 6.0.0 ("Failed to initialize samplers"). Le kwarg de template
                // suffit à couper le thinking et a été validé sur Bonsai :
                // schéma JSON + échantillonnage + enable_thinking=false produit
                // une réponse non vide.
                configured = configured
                    .withChatTemplateKwargs(mapOf("enable_thinking" to enabled.toString()))
            }

            if (stopSequences.isNotEmpty()) {
                configured = configured.withStopStrings(*stopSequences.toTypedArray())
            }
            configured
        }
    }

    /**
     * Le prompt de l'Orchestrateur décrit le contrat complet `tutor-draft-v1`.
     * Pour le petit modèle embarqué, on remplace cette partie par une sortie
     * minimale : seule la réponse est générée. Les citations sont déterministes
     * et ajoutées après la génération à partir des preuves fournies.
     */
    private fun answerOnlyPrompt(
        prompt: PromptBundle,
        requiresFollowUp: Boolean,
    ): PromptBundle {
        val instruction = if (requiresFollowUp) {
            """
            Retourne uniquement un objet JSON de la forme :
            {"answer": "réponse en texte brut", "followUpQuestion": "question courte"}
            Ne produis ni steps, ni citations, ni confidence : l'Orchestrateur les ajoute.
            """.trimIndent()
        } else {
            """
            Retourne uniquement un objet JSON de la forme :
            {"answer": "réponse en texte brut"}
            Ne produis ni steps, ni citations, ni followUpQuestion, ni confidence :
            l'Orchestrateur ajoute les citations à partir des preuves fournies.
            """.trimIndent()
        }
        val marker = "Format de sortie obligatoire :"
        val markerIndex = prompt.system.indexOf(marker, ignoreCase = true)
        val rewrittenSystem = (if (markerIndex >= 0) {
            prompt.system.substring(0, markerIndex).trimEnd() +
                "\n" + marker + "\n" + instruction
        } else {
            prompt.system.trimEnd() + "\n\n" + marker + "\n" + instruction
        })
            .replace(
                "Chaque affirmation pédagogique doit citer un identifiant de preuve [P1], [P2], etc.",
                "Les citations sont ajoutées automatiquement par l'Orchestrateur ; " +
                    "n'écris pas d'identifiant [P1] dans la réponse.",
            )
        val rewrittenMessages = prompt.messages.map { message ->
            if (message.role != PromptRole.SYSTEM) {
                message
            } else {
                message.copy(
                    content = message.content
                        .replace(
                            "Chaque affirmation pédagogique doit citer un identifiant de preuve [P1], [P2], etc.",
                            "Les citations sont ajoutées automatiquement par l'Orchestrateur ; " +
                                "n'écris pas d'identifiant [P1] dans la réponse.",
                        )
                        .replace(
                            "Les identifiants entre crochets sont les références à citer.",
                            "Les identifiants entre crochets servent à l'Orchestrateur ; " +
                                "ne les recopie pas dans la réponse.",
                        ),
                )
            }
        }
        return prompt.copy(system = rewrittenSystem, messages = rewrittenMessages)
    }

    /**
     * Transforme la sortie minimale du modèle en `tutor-draft-v1` complet.
     * Les citations sont celles des preuves réellement injectées dans le
     * prompt : le modèle ne peut donc pas en inventer.
     */
    private fun completeDraft(
        rawText: String,
        evidence: List<TutorDraftSchema.EvidenceId>,
        requiresFollowUp: Boolean,
    ): String? {
        val start = rawText.indexOf('{')
        val end = rawText.lastIndexOf('}')
        val payload = if (start >= 0 && end > start) {
            rawText.substring(start, end + 1)
        } else {
            rawText
        }
        val draftObject = runCatching {
            json.parseToJsonElement(payload).jsonObject
        }.getOrNull() ?: return null
        val answer = draftObject["answer"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (answer.isBlank()) return null
        val followUpQuestion = if (requiresFollowUp) {
            draftObject["followUpQuestion"]
                ?.jsonPrimitive
                ?.contentOrNull
                ?.trim()
                ?.takeIf { question -> question.isNotBlank() }
        } else {
            null
        }
        return buildJsonObject {
            put("answer", answer)
            putJsonArray("citations") {
                evidence.forEach { item ->
                    add(
                        buildJsonObject {
                            put("resourceId", item.resourceId)
                            put("passageId", item.passageId)
                        },
                    )
                }
            }
            if (followUpQuestion != null) {
                put("followUpQuestion", followUpQuestion)
            }
        }.toString()
    }

    private fun installModelAsset(spec: OnDeviceModelSpec): File {
        val directory = File(appContext.filesDir, MODEL_DIRECTORY).apply { mkdirs() }
        val target = File(directory, spec.assetFileName)
        val expectedLength = spec.expectedBytes.takeIf { it > 0L } ?: assetLength(spec)

        if (target.isFile && (expectedLength <= 0L || target.length() == expectedLength)) {
            return target
        }

        val temporary = File(directory, "${target.name}.part")
        temporary.delete()
        try {
            appContext.assets.open(spec.assetName).use { input ->
                FileOutputStream(temporary).use { output ->
                    input.copyTo(output, COPY_BUFFER_BYTES)
                    output.fd.sync()
                }
            }
            if (temporary.length() <= 0L ||
                (expectedLength > 0L && temporary.length() != expectedLength)
            ) {
                throw IllegalStateException(
                    "Copie incomplète du modèle : ${temporary.length()} octets " +
                        "(attendu $expectedLength).",
                )
            }
            if (target.exists() && !target.delete()) {
                throw IllegalStateException("Impossible de remplacer ${target.absolutePath}.")
            }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
            Log.i(TAG, "Modèle copié dans ${target.absolutePath} (${target.length()} octets).")
            return target
        } catch (error: Throwable) {
            temporary.delete()
            throw error
        }
    }

    private fun assetLength(spec: OnDeviceModelSpec): Long = try {
        appContext.assets.openFd(spec.assetName).use { descriptor -> descriptor.length }
    } catch (_: FileNotFoundException) {
        -1L
    } catch (_: IOException) {
        -1L
    }

    private fun finishReason(raw: String?): FinishReason = when (raw?.lowercase()) {
        "stop" -> FinishReason.STOP
        "length" -> FinishReason.LENGTH
        "cancelled" -> FinishReason.CANCELLED
        null -> FinishReason.UNKNOWN
        else -> FinishReason.UNKNOWN
    }

    private fun cancelledFailure(): OrchestratorResult.Failure = failure(
        code = OrchestratorErrorCode.CANCELLED,
        message = "Génération locale annulée.",
        action = RecoveryAction.NONE,
    )

    private fun failure(
        code: OrchestratorErrorCode,
        message: String,
        action: RecoveryAction,
    ): OrchestratorResult.Failure = OrchestratorResult.Failure(
        OrchestratorError(
            code = code,
            recoverable = code != OrchestratorErrorCode.CANCELLED,
            userMessageKey = "error.${code.name.lowercase()}",
            recommendedAction = action,
            debugMessage = message,
        ),
    )

    companion object {
        // Conservés pour les appels historiques : le choix réel du modèle est
        // porté par OnDeviceModelSpec et OnDeviceModelSelector.
        const val DEFAULT_MODEL_ASSET = "models/qwen2.5-0.5b-instruct-q4_k_m.gguf"
        const val DEFAULT_MODEL_ID = "qwen2.5-0.5b-instruct-q4_k_m"

        private const val TAG = "MwalimuOnDeviceAI"
        private const val MODEL_DIRECTORY = "models"
        private const val MODEL_BATCH_SIZE = 512
        private const val COPY_BUFFER_BYTES = 1 shl 20
        private const val NANOS_PER_MILLI = 1_000_000L
        private const val DEFAULT_SEED = 42
    }
}

private fun defaultThreads(): Int =
    Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
