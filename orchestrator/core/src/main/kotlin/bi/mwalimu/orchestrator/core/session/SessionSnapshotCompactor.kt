package bi.mwalimu.orchestrator.core.session

import bi.mwalimu.orchestrator.core.common.coreFailure
import bi.mwalimu.orchestrator.error.OrchestratorErrorCode
import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.error.RecoveryAction
import bi.mwalimu.orchestrator.model.ConversationTurn
import bi.mwalimu.orchestrator.model.LearningState
import bi.mwalimu.orchestrator.model.OrchestratorConfig
import bi.mwalimu.orchestrator.model.SessionSnapshot

/**
 * Mesure la taille d'un snapshot tel qu'il sera réellement persisté.
 *
 * Le noyau ne connaît pas le format de stockage ; le runtime fournit une
 * implémentation fondée sur son codec (JSON, protobuf, etc.).
 */
fun interface SessionSnapshotSizer {
    fun sizeBytes(snapshot: SessionSnapshot): Int
}

/**
 * Applique des bornes déterministes au snapshot avant sauvegarde.
 *
 * La compaction par défaut conserve :
 * - l'identité et le statut de la session ;
 * - la progression de leçon ;
 * - l'état d'apprentissage courant ;
 * - les derniers tours et les dernières actions de tableau, dans des limites
 *   fixes.
 *
 * Si un mesureur de taille est fourni, les données les moins critiques sont
 * retirées progressivement jusqu'à respecter [OrchestratorConfig.maxSessionSnapshotBytes].
 * Les données critiques ne sont jamais supprimées : un snapshot encore trop
 * volumineux produit une erreur de persistance explicite.
 */
class SessionSnapshotCompactor(
    private val config: OrchestratorConfig = OrchestratorConfig(),
) {

    fun compact(snapshot: SessionSnapshot): OrchestratorResult<SessionSnapshot> {
        if (snapshot.schemaVersion != SessionSnapshot.CURRENT_SCHEMA_VERSION) {
            return coreFailure(
                code = OrchestratorErrorCode.PERSISTENCE_FAILED,
                recoverable = true,
                debugMessage = "Unsupported session schema ${snapshot.schemaVersion}, expected " +
                    "${SessionSnapshot.CURRENT_SCHEMA_VERSION}.",
                recommendedAction = RecoveryAction.CREATE_NEW_SESSION,
            )
        }

        val turnLimit = config.maxSessionTurns.coerceAtLeast(0)
        val boardLimit = config.maxSessionBoardActions.coerceAtLeast(0)
        val errorLimit = config.maxSessionLearningErrors.coerceAtLeast(0)
        val strategyLimit = config.maxSessionStrategies.coerceAtLeast(0)
        val masteryLimit = config.maxSessionMasteryEntries.coerceAtLeast(0)
        val turnCharacters = config.maxSessionTurnCharacters.coerceAtLeast(0)
        val summaryCharacters = config.maxSessionSummaryCharacters.coerceAtLeast(0)

        val learning = snapshot.learningState
        val lastAnswer = learning.lastAnswer
        val summary = snapshot.conversationSummary
        val boundedLearning = learning.copy(
            mastery = learning.mastery.takeLast(masteryLimit),
            recentErrors = learning.recentErrors.takeLast(errorLimit).map { error ->
                error.copy(description = error.description.truncate(turnCharacters))
            },
            strategiesUsed = learning.strategiesUsed.takeLast(strategyLimit),
            lastAnswer = lastAnswer?.copy(
                normalizedAnswer = lastAnswer.normalizedAnswer.truncate(turnCharacters),
                matchedAnswer = lastAnswer.matchedAnswer?.truncate(turnCharacters),
            ),
        )

        return OrchestratorResult.Success(
            snapshot.copy(
                schemaVersion = SessionSnapshot.CURRENT_SCHEMA_VERSION,
                conversationSummary = summary?.copy(
                    text = summary.text.truncate(summaryCharacters),
                ),
                recentTurns = snapshot.recentTurns
                    .takeLast(turnLimit)
                    .map { turn -> turn.bounded(turnCharacters) },
                lastBoardActions = snapshot.lastBoardActions.takeLast(boardLimit),
                learningState = boundedLearning,
            ),
        )
    }

    fun compactToFit(
        snapshot: SessionSnapshot,
        sizer: SessionSnapshotSizer?,
    ): OrchestratorResult<SessionSnapshot> {
        val compacted = when (val result = compact(snapshot)) {
            is OrchestratorResult.Success -> result.value
            is OrchestratorResult.Failure -> return result
        }
        if (sizer == null || sizer.sizeBytes(compacted) <= maxBytes()) {
            return OrchestratorResult.Success(compacted)
        }

        var candidate = compacted
        candidate = candidate.copy(lastBoardActions = emptyList())
        if (fits(candidate, sizer)) return OrchestratorResult.Success(candidate)

        while (candidate.recentTurns.isNotEmpty()) {
            candidate = candidate.copy(recentTurns = candidate.recentTurns.dropOldestHalf())
            if (fits(candidate, sizer)) return OrchestratorResult.Success(candidate)
        }

        if (candidate.conversationSummary != null) {
            candidate = candidate.copy(conversationSummary = null)
            if (fits(candidate, sizer)) return OrchestratorResult.Success(candidate)
        }

        while (candidate.learningState.recentErrors.isNotEmpty()) {
            candidate = candidate.copy(
                learningState = candidate.learningState.copy(
                    recentErrors = candidate.learningState.recentErrors.dropOldestHalf(),
                ),
            )
            if (fits(candidate, sizer)) return OrchestratorResult.Success(candidate)
        }

        while (candidate.learningState.mastery.isNotEmpty()) {
            candidate = candidate.copy(
                learningState = candidate.learningState.copy(
                    mastery = candidate.learningState.mastery.dropOldestHalf(),
                ),
            )
            if (fits(candidate, sizer)) return OrchestratorResult.Success(candidate)
        }

        if (candidate.learningState.strategiesUsed.isNotEmpty()) {
            candidate = candidate.copy(
                learningState = candidate.learningState.copy(strategiesUsed = emptyList()),
            )
            if (fits(candidate, sizer)) return OrchestratorResult.Success(candidate)
        }

        return coreFailure(
            code = OrchestratorErrorCode.PERSISTENCE_FAILED,
            recoverable = false,
            debugMessage = "Session snapshot still exceeds ${maxBytes()} bytes after compaction.",
            recommendedAction = RecoveryAction.SHOW_GENERIC_MESSAGE,
        )
    }

    private fun fits(
        snapshot: SessionSnapshot,
        sizer: SessionSnapshotSizer,
    ): Boolean = sizer.sizeBytes(snapshot) <= maxBytes()

    private fun maxBytes(): Int = config.maxSessionSnapshotBytes.coerceAtLeast(1)

    private fun ConversationTurn.bounded(maxCharacters: Int): ConversationTurn = copy(
        text = text.truncate(maxCharacters),
    )

    private fun String.truncate(maxCharacters: Int): String =
        if (length <= maxCharacters) this else take(maxCharacters)

    private fun <T> List<T>.dropOldestHalf(): List<T> {
        if (size <= 1) return emptyList()
        return drop(size / 2)
    }
}
