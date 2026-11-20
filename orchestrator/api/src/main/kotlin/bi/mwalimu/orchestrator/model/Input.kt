package bi.mwalimu.orchestrator.model

import java.time.Instant

data class StudentInput(
    val inputId: InputId,
    val studentId: StudentId,
    val sessionId: SessionId,
    val type: InputType,
    val content: String,
    val language: LanguageCode,
    val timestamp: Instant,
    val recognitionConfidence: Float? = null,
    val metadata: Map<String, String> = emptyMap(),
)

data class NormalizedInput(
    val inputId: InputId,
    val studentId: StudentId,
    val sessionId: SessionId,
    val type: InputType,
    val originalContent: String,
    val normalizedContent: String,
    val language: LanguageCode,
    val recognitionConfidence: Float? = null,
    val isCommand: Boolean = false,
    val estimatedTokens: Int = 0,
)
