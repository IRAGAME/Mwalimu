package bi.mwalimu.orchestrator.core

/**
 * Point d'ancrage du noyau pur de l'Orchestrateur.
 *
 * Le module contient les composants déterministes d'input, d'intention, de
 * contexte, de retrieval, de prompt, de décision pédagogique, de correction,
 * de validation, de flux de leçon et de tableau noir. Aucun composant Android
 * ni fournisseur LLM n'y est autorisé.
 */
object OrchestratorCore {
    const val MODULE_NAME: String = "orchestrator-core"
}
