package bi.mwalimu.orchestrator.spi

import bi.mwalimu.orchestrator.error.OrchestratorResult
import bi.mwalimu.orchestrator.model.LearnerProfile
import bi.mwalimu.orchestrator.model.SessionId
import bi.mwalimu.orchestrator.model.SessionSnapshot
import bi.mwalimu.orchestrator.model.StudentId

/**
 * Persistance des sessions. Le noyau ne dépend ni de SQLite, ni de Room,
 * ni de DataStore : l'adaptateur Android choisit l'implémentation.
 */
interface SessionStorePort {
    suspend fun load(
        studentId: StudentId,
        sessionId: SessionId,
    ): OrchestratorResult<SessionSnapshot>

    /**
     * Charge une session par son identifiant global.
     *
     * Les identifiants de session sont uniques sur l'appareil. Cette méthode
     * permet à l'API de retrouver une session après un redémarrage sans
     * connaître d'avance l'élève propriétaire.
     */
    suspend fun find(sessionId: SessionId): OrchestratorResult<SessionSnapshot>

    /**
     * Dernière session récupérable de l'élève (ACTIVE ou PAUSED).
     *
     * Une session terminée ou fermée ne doit pas être renvoyée ici.
     */
    suspend fun latestFor(studentId: StudentId): OrchestratorResult<SessionSnapshot?>

    suspend fun save(snapshot: SessionSnapshot): OrchestratorResult<Unit>

    suspend fun delete(
        studentId: StudentId,
        sessionId: SessionId,
    ): OrchestratorResult<Unit>
}

/**
 * Profil pédagogique persistant, distinct de la mémoire de conversation.
 */
interface LearnerProfileStorePort {
    suspend fun get(studentId: StudentId): OrchestratorResult<LearnerProfile?>

    suspend fun update(profile: LearnerProfile): OrchestratorResult<Unit>
}
