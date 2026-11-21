package bi.mwalimu.app.orchestrator

import bi.mwalimu.app.content.LessonAnswerer
import bi.mwalimu.orchestrator.api.MwalimuOrchestrator
import bi.mwalimu.orchestrator.error.OrchestratorError
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.ConversationRole
import bi.mwalimu.orchestrator.model.CreateSessionRequest
import bi.mwalimu.orchestrator.model.GradeLevel
import bi.mwalimu.orchestrator.model.InputId
import bi.mwalimu.orchestrator.model.InputType
import bi.mwalimu.orchestrator.model.LanguageCode
import bi.mwalimu.orchestrator.model.ModuleId
import bi.mwalimu.orchestrator.model.ResumeSessionRequest
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.SessionStatus
import bi.mwalimu.orchestrator.model.StudentId
import bi.mwalimu.orchestrator.model.StudentInput
import bi.mwalimu.orchestrator.model.TutorWarning
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.Locale
import java.util.UUID

data class TutorMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val speechText: String = text,
    val sources: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

data class TutorUiState(
    val messages: List<TutorMessage> = emptyList(),
    val isSending: Boolean = false,
    val isRestoring: Boolean = false,
)

/**
 * Passerelle UI → Orchestrateur.
 *
 * La session est créée au premier envoi, puis restaurée au redémarrage via
 * `latestSession`. Une session en pause est reprise avant le tour suivant.
 */
class TutorSessionController(
    private val orchestrator: MwalimuOrchestrator,
    private val studentId: StudentId = StudentId("student-local"),
    private val language: LanguageCode = LanguageCode.FRENCH,
    private val grade: GradeLevel = GradeLevel("G7"),
    private val moduleId: ModuleId = ModuleId("BI-G7-ENT-001"),
    private val welcomeMessage: String = tutorWelcomeMessage(""),
    /**
     * Réponses immédiates aux questions de cours déjà couvertes par la leçon.
     * Le modèle de langue n'est appelé que si aucune section ne répond
     * clairement à la question.
     */
    private val localAnswerer: LessonAnswerer? = null,
    /**
     * Garde le modèle de langue pour les questions ouvertes. Désactivé par
     * défaut : sur un appareil 4 Go, une génération Qwen peut dépasser la
     * minute. La réponse de cadrage de la leçon est alors immédiate.
     */
    private val useAiForOpenQuestions: Boolean = false,
    /**
     * Portée longue durée pour les tours du tuteur. Une génération locale peut
     * durer plusieurs dizaines de secondes : elle ne doit pas être annulée
     * quand l'écran est recréé ou que l'élève change d'onglet. L'application
     * fournit sa portée ; les tests peuvent garder la portée par défaut.
     */
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {

    private val mutex = Mutex()
    private var session: SessionSnapshot? = null
    private var restored = false
    private var nextMessageId = 2L

    private val _state = MutableStateFlow(
        TutorUiState(
            messages = listOf(
                TutorMessage(
                    id = 1L,
                    fromUser = false,
                    text = welcomeMessage,
                ),
            ),
        ),
    )
    val state: StateFlow<TutorUiState> = _state.asStateFlow()

    /**
     * Met à jour le message d'accueil quand le profil vient d'être créé.
     * Une conversation déjà commencée ou restaurée n'est jamais réécrite.
     */
    fun updateWelcomeMessage(learnerName: String) {
        val message = tutorWelcomeMessage(learnerName)
        _state.update { current ->
            if (current.messages.size == 1 && current.messages.first().id == 1L) {
                current.copy(
                    messages = listOf(
                        current.messages.first().copy(
                            text = message,
                            speechText = message,
                        ),
                    ),
                )
            } else {
                current
            }
        }
    }

    suspend fun restore() = mutex.withLock {
        if (restored) return@withLock
        restored = true
        _state.update { current -> current.copy(isRestoring = true) }
        try {
            when (val latest = orchestrator.sessions.latestSession(studentId)) {
                is OrchestratorResult.Success -> {
                    val snapshot = latest.value ?: return@withLock
                    if (!isCompatible(snapshot)) return@withLock
                    session = snapshot
                    val restoredMessages = snapshot.recentTurns.map { turn ->
                        val fromUser = turn.role == ConversationRole.STUDENT
                        TutorMessage(
                            id = nextMessageId++,
                            fromUser = fromUser,
                            text = turn.text,
                            // Le snapshot ne conserve ni citations ni statut de
                            // validation. Il ne faut donc pas laisser croire que
                            // la réponse restaurée a été vérifiée dans cette
                            // session.
                            warnings = if (fromUser) {
                                emptyList()
                            } else {
                                listOf(
                                    "Réponse issue de ton historique : ouvre la leçon " +
                                        "pour vérifier sa source.",
                                )
                            },
                        )
                    }
                    if (restoredMessages.isNotEmpty()) {
                        _state.update { current ->
                            current.copy(messages = current.messages + restoredMessages)
                        }
                    }
                }
                is OrchestratorResult.Failure -> Unit
            }
        } finally {
            _state.update { current -> current.copy(isRestoring = false) }
        }
    }

    suspend fun send(
        rawText: String,
        inputType: InputType = InputType.TEXT,
    ): TutorMessage? = mutex.withLock {
        val text = rawText.trim()
        if (text.isBlank() || _state.value.isSending) return@withLock null
        _state.update { current ->
            current.copy(
                messages = current.messages + TutorMessage(
                    id = nextMessageId++,
                    fromUser = true,
                    text = text,
                ),
                isSending = true,
            )
        }
        var assistantMessage: TutorMessage? = null
        try {
            val localAnswer = localAnswerer?.let { answerer ->
                val direct = runCatching { answerer.answer(text) }.getOrNull()
                if (direct != null || useAiForOpenQuestions) {
                    direct
                } else {
                    answerer.fallbackAnswer()
                }
            }
            if (localAnswer != null) {
                val message = TutorMessage(
                    id = nextMessageId++,
                    fromUser = false,
                    text = localAnswer.text,
                    speechText = localAnswer.speechText,
                    sources = listOf(localAnswer.sourceTitle),
                    warnings = listOf(localAnswer.warning),
                )
                assistantMessage = message
                _state.update { current ->
                    current.copy(messages = current.messages + message)
                }
                return@withLock message
            }

            val activeSession = when (val resolved = ensureSession()) {
                is OrchestratorResult.Success -> resolved.value
                is OrchestratorResult.Failure -> {
                    assistantMessage = appendFailure(resolved.error)
                    if (resolved.error.code == OrchestratorErrorCode.SESSION_NOT_FOUND) {
                        session = null
                    }
                    return@withLock assistantMessage
                }
            }
            val input = StudentInput(
                inputId = InputId("input-${UUID.randomUUID()}"),
                studentId = studentId,
                sessionId = activeSession.sessionId,
                type = inputType,
                content = text,
                language = language,
                timestamp = Instant.now(),
                metadata = mapOf(
                    "source" to if (inputType == InputType.VOICE_TRANSCRIPT) {
                        "android_voice"
                    } else {
                        "android_tutor"
                    },
                ),
            )
            when (val result = orchestrator.conversation.process(input)) {
                is OrchestratorResult.Success -> {
                    val turn = result.value
                    val unusable = isPlaceholderAnswer(turn.assistantText)
                    val answerText = if (unusable) {
                        "Je n'ai pas trouvé une réponse fiable dans la leçon. " +
                            "Reformule ta question ou ouvre la fiche pour vérifier."
                    } else {
                        turn.assistantText
                    }
                    val message = TutorMessage(
                        id = nextMessageId++,
                        fromUser = false,
                        text = answerText,
                        speechText = if (unusable) answerText else turn.speechText,
                        sources = turn.citations
                            .map { citation -> citation.title }
                            .distinct(),
                        warnings = childFacingWarnings(turn.warnings) + if (unusable) {
                            listOf("Le tuteur local n'a pas produit une réponse fiable.")
                        } else {
                            emptyList()
                        },
                    )
                    assistantMessage = message
                    _state.update { current ->
                        current.copy(messages = current.messages + message)
                    }
                    refreshSession(activeSession)
                }
                is OrchestratorResult.Failure -> {
                    assistantMessage = appendFailure(result.error)
                    if (result.error.code == OrchestratorErrorCode.SESSION_NOT_FOUND ||
                        result.error.code == OrchestratorErrorCode.PERSISTENCE_FAILED
                    ) {
                        session = null
                    }
                }
            }
        } finally {
            _state.update { current -> current.copy(isSending = false) }
        }
        assistantMessage
    }

    /**
     * Lance un tour sans le lier à la composition Compose.
     *
     * L'UI observe `state` : la réponse apparaîtra même si l'écran a été
     * recréé pendant la génération. C'est indispensable avec un modèle local
     * lent, où un tour peut dépasser la durée de vie d'une activité.
     */
    fun sendAsync(
        rawText: String,
        inputType: InputType = InputType.TEXT,
    ): Job = scope.launch {
        send(rawText, inputType)
    }

    /**
     * Variante pour les écrans qui ont besoin de lire la réponse (par exemple
     * pour la synthèse vocale). Le tour reste attaché à la portée applicative :
     * quitter l'écran annule seulement l'attente, pas la génération.
     */
    fun sendAsyncWithResult(
        rawText: String,
        inputType: InputType = InputType.TEXT,
    ): Deferred<TutorMessage?> = scope.async {
        send(rawText, inputType)
    }

    private fun isCompatible(snapshot: SessionSnapshot): Boolean =
        snapshot.grade == grade &&
            snapshot.language == language &&
            snapshot.currentModuleId == moduleId

    private suspend fun ensureSession(): OrchestratorResult<SessionSnapshot> {
        val current = session
        if (current != null) {
            when (current.status) {
                SessionStatus.ACTIVE -> return OrchestratorResult.Success(current)
                SessionStatus.PAUSED -> {
                    val resumed = orchestrator.sessions.resume(
                        ResumeSessionRequest(
                            studentId = studentId,
                            sessionId = current.sessionId,
                        ),
                    )
                    if (resumed is OrchestratorResult.Success) {
                        session = resumed.value
                    }
                    return resumed
                }
                SessionStatus.COMPLETED,
                SessionStatus.CLOSED,
                -> session = null
            }
        }

        when (val latest = orchestrator.sessions.latestSession(studentId)) {
            is OrchestratorResult.Success -> {
                val snapshot = latest.value
                if (snapshot != null && isCompatible(snapshot)) {
                    session = snapshot
                    return ensureSession()
                }
            }
            is OrchestratorResult.Failure -> {
                if (latest.error.code != OrchestratorErrorCode.SESSION_NOT_FOUND) {
                    return latest
                }
            }
        }

        val created = orchestrator.sessions.create(
            CreateSessionRequest(
                studentId = studentId,
                language = language,
                grade = grade,
                moduleId = moduleId,
            ),
        )
        if (created is OrchestratorResult.Success) {
            session = created.value
        }
        return created
    }

    private suspend fun refreshSession(previous: SessionSnapshot) {
        when (val refreshed = orchestrator.sessions.getSession(previous.sessionId)) {
            is OrchestratorResult.Success -> session = refreshed.value
            is OrchestratorResult.Failure -> Unit
        }
    }

    private fun appendFailure(error: OrchestratorError): TutorMessage {
        val message = TutorMessage(
            id = nextMessageId++,
            fromUser = false,
            text = userMessage(error),
        )
        _state.update { current ->
            current.copy(messages = current.messages + message)
        }
        return message
    }

    /**
     * Les avertissements du validateur sont des diagnostics internes. Seuls
     * ceux qui concernent le statut de la source sont utiles à l'élève ; les
     * autres (exemple manquant, confiance du modèle) restent dans les tests et
     * ne doivent pas apparaître dans la bulle du tuteur.
     */
    private fun childFacingWarnings(warnings: List<TutorWarning>): List<String> =
        warnings.mapNotNull { warning ->
            when (warning.code) {
                "RECONSTRUCTED_CONTENT",
                "CONTENT_IN_REVIEW",
                "UNVERIFIED_CONTENT",
                -> warning.message

                "FALLBACK_TO_SOURCE" ->
                    "Réponse reprise directement de la leçon."

                "SOURCE_UNAVAILABLE" ->
                    "Aucune source vérifiée n'est disponible pour cette réponse."

                else -> null
            }
        }.distinct()

    private fun userMessage(error: OrchestratorError): String = when (error.code) {
        OrchestratorErrorCode.AI_ENGINE_UNAVAILABLE,
        OrchestratorErrorCode.GENERATION_TIMEOUT,
        -> "Le moteur local est indisponible pour le moment. Réessaie dans un instant."

        OrchestratorErrorCode.PERSISTENCE_FAILED ->
            "Je n'ai pas pu enregistrer la session. Vérifie l'espace de stockage et réessaie."

        OrchestratorErrorCode.EDUCATION_CORE_UNAVAILABLE,
        OrchestratorErrorCode.RESOURCE_NOT_FOUND,
        -> "Le contenu local est indisponible pour cette question. Choisis une autre notion."

        OrchestratorErrorCode.LANGUAGE_NOT_SUPPORTED ->
            "Cette langue n'est pas encore disponible. Continue en français pour le moment."

        OrchestratorErrorCode.CONTEXT_LIMIT_EXCEEDED ->
            "La conversation est devenue trop longue. Je vais repartir d'un contexte plus court."

        OrchestratorErrorCode.SESSION_NOT_FOUND ->
            "Je n'ai pas retrouvé la session. Je vais en ouvrir une nouvelle au prochain message."

        OrchestratorErrorCode.INVALID_REQUEST,
        OrchestratorErrorCode.UNKNOWN_INTENT,
        OrchestratorErrorCode.RESPONSE_INVALID,
        OrchestratorErrorCode.PEDAGOGICAL_VALIDATION_FAILED,
        OrchestratorErrorCode.CANCELLED,
        OrchestratorErrorCode.INTERNAL_ERROR,
        -> "Je n'ai pas pu répondre à cette question. Essaie de la reformuler simplement."
    }

    private fun isPlaceholderAnswer(text: String): Boolean =
        text.trim().lowercase(Locale.FRENCH) in PLACEHOLDER_ANSWERS

    private companion object {
        val PLACEHOLDER_ANSWERS = setOf(
            "réponse en texte brut",
            "reponse en texte brut",
            "réponse non vide",
            "reponse non vide",
        )
    }
}

fun tutorWelcomeMessage(learnerName: String): String {
    val greeting = learnerName.trim()
        .takeIf { it.isNotBlank() }
        ?.let { "Bonjour $it !" }
        ?: "Bonjour !"
    return "$greeting Je suis MWALIMU, ton tuteur de 7e année. " +
        "Je peux t'expliquer l'entrepreneuriat et le français. " +
        "Pose-moi une question à l'écrit ou à l'oral : je t'explique pas à pas."
}
