package bi.mwalimu.orchestrator.model

import bi.mwalimu.orchestrator.error.OrchestratorError

data class PromptMessage(
    val role: PromptRole,
    val content: String,
)

data class PromptBundle(
    val system: String,
    val messages: List<PromptMessage>,
    val responseFormat: ResponseFormat = ResponseFormat.Text,
    val templateId: String,
    val templateVersion: String,
    val estimatedInputTokens: Int = 0,
)

data class GenerationParameters(
    val maxOutputTokens: Int = 512,
    val temperature: Double = 0.2,
    val topP: Double = 0.9,
    val stopSequences: List<String> = emptyList(),
)

data class GenerationRequest(
    val requestId: RequestId,
    val prompt: PromptBundle,
    val parameters: GenerationParameters = GenerationParameters(),
    val locale: LanguageCode,
)

data class TokenUsage(
    val inputTokens: Int = 0,
    val outputTokens: Int = 0,
    val totalTokens: Int = 0,
)

data class GenerationResponse(
    val requestId: RequestId,
    val rawText: String,
    val finishReason: FinishReason,
    val modelId: String,
    val usage: TokenUsage = TokenUsage(),
    val latencyMs: Long = 0,
)

data class AiCapabilities(
    val modelId: String,
    val contextWindowTokens: Int,
    val maxOutputTokens: Int,
    val supportedLanguages: Set<LanguageCode>,
    val supportsJsonMode: Boolean,
    val supportsStreaming: Boolean,
    val supportedResponseSchemas: Set<String> = setOf(TutorDraftContract.SCHEMA_ID),
)

sealed interface GenerationStreamEvent {
    data class Delta(val text: String) : GenerationStreamEvent
    data class Completed(val response: GenerationResponse) : GenerationStreamEvent
    data class Failed(val error: OrchestratorError) : GenerationStreamEvent
}
