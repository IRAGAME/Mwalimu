package bi.mwalimu.orchestrator.model

/**
 * Contrat de sortie du moteur IA pour une réponse de tuteur.
 *
 * Le LLM ne produit jamais un [TutorTurn] : il produit un objet JSON
 * `tutor-draft-v1` que l'Orchestrateur parse, valide et éventuellement remplace
 * par un fallback déterministe. Ce contrat est la seule interface de sortie
 * attendue d'un moteur génératif.
 *
 * Les constantes sont partagées par le prompt, le parseur et le validateur afin
 * d'éviter que la description envoyée au modèle diverge des contrôles réels.
 */
object TutorDraftContract {
    const val SCHEMA_ID = "tutor-draft-v1"
    const val VERSION = "1.0"
    const val MAX_ANSWER_CHARACTERS = 1_500
    const val MAX_STEPS = 8

    /**
     * Instruction compacte injectée dans le prompt système.
     *
     * Elle reprend les champs obligatoires et les règles que le validateur
     * applique ensuite. Le schéma JSON complet reste la référence normative.
     */
    val promptInstruction: String = """
        FORMAT DE SORTIE OBLIGATOIRE — $SCHEMA_ID
        Retourne un seul objet JSON, sans texte autour et sans bloc Markdown :
        {
          "answer": "réponse non vide, en texte brut",
          "steps": [],
          "citations": [
            {
              "resourceId": "identifiant resource fourni dans PREUVES",
              "passageId": "identifiant passage fourni dans PREUVES",
              "quote": "extrait exact de la preuve ou null"
            }
          ],
          "followUpQuestion": null,
          "confidence": "LOW | MEDIUM | HIGH"
        }
        Règles du contrat :
        - "answer" est obligatoire et ne doit pas être vide.
        - "answer" ne dépasse pas $MAX_ANSWER_CHARACTERS caractères.
        - "steps" contient 0 à $MAX_STEPS étapes courtes destinées à l'élève, ou une liste vide.
          N'y mets pas de consignes au professeur ("Dites que...", "Vérifiez...").
        - "followUpQuestion" est facultatif : null sauf si le prompt demande explicitement
          une question de suivi.
        - Chaque citation doit désigner une preuve réellement fournie ; n'invente aucun identifiant.
        - "quote", s'il est présent, doit être un extrait exact du texte de la preuve.
        - "confidence" est indicatif : seul le validateur décide de la suite.
        - Ne produis aucune action de tableau ni aucun contenu hors de cet objet JSON.
    """.trimIndent()
}
