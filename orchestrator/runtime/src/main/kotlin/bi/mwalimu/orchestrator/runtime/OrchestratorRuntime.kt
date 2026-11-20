package bi.mwalimu.orchestrator.runtime

/**
 * Point d'ancrage du runtime de l'Orchestrateur.
 *
 * Le câblage concret entre les ports, le noyau et l'application Android sera
 * ajouté en Phase 7. Ce module ne doit pas être utilisé par le noyau.
 */
object OrchestratorRuntime {
    const val MODULE_NAME: String = "orchestrator-runtime"
}
