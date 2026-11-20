# MWALIMU AI ORCHESTRATOR — Phase 4 : fonctionnalités centrales

Statut : **Phase 4 livrée, en attente de validation avant la Phase 5**.

> Mise à jour : le contrôleur pédagogique, le validateur, le flux de leçon et
> le tableau noir ont depuis été livrés en Phase 5. Voir
> `PHASE_5_PEDAGOGY.md` pour l'état courant.

Cette phase ajoute les composants déterministes du tour, sans contrôleur
pédagogique complet, sans validateur de réponse et sans branchement Android.

---

## 1. Composants ajoutés

| Composant | Interface | Implémentation | Rôle |
| --- | --- | --- | --- |
| Input Processor | `InputProcessor` | `DeterministicInputProcessor` | nettoyer le texte, détecter les commandes, estimer les tokens |
| Intent Manager | `IntentManager` | `DeterministicIntentManager` | classifier l'intention par règles, sans LLM |
| Context Manager | `ContextManager` | `BudgetedContextManager` | assembler et borner le contexte du tour |
| Retrieval Manager | `RetrievalManager` | `EducationCoreRetrievalManager` | rechercher et sélectionner les preuves |
| Prompt Builder | `PromptBuilder` | `VersionedPromptBuilder` | construire un prompt versionné et contraint |
| AI Gateway | `AiGateway` | `CoroutineAiGateway` | timeout, relance, annulation et propagation d'erreurs |

Les composants sont dans `orchestrator/core` et ne dépendent que de
`orchestrator:api` et de `kotlinx-coroutines-core`.

---

## 2. Input Processor

`DeterministicInputProcessor` :

- normalise les espaces, les apostrophes et les caractères de contrôle ;
- conserve les accents dans le texte normalisé ;
- détecte les commandes explicites (`/suivant`, `répète`, `plus simple`,
  `indice`, etc.) ;
- estime le nombre de tokens avec une approximation déterministe ;
- renvoie `INVALID_REQUEST` avec une action de clarification si le texte est
  vide.

Aucun STT n'est appelé : la transcription vocale reste fournie par
`StudentInput`.

---

## 3. Intent Manager

`DeterministicIntentManager` fonctionne uniquement par règles :

- commandes de navigation, répétition, simplification, exemple, indice,
  correction, résumé et exercice ;
- détection des questions et des demandes d'explication ;
- prise en compte du contexte d'exercice pour une réponse d'élève ;
- seuil de confiance configurable ;
- résultat `UNKNOWN` avec question de clarification si aucune règle ne
  s'applique.

Le fallback LLM reste désactivé par défaut. `allowLlmIntentFallback` est
conservé dans la configuration comme point d'extension futur.

---

## 4. Context Manager

`BudgetedContextManager` :

- vérifie la cohérence des identifiants élève / session / profil ;
- refuse une session fermée ;
- construit le `TurnContext` à partir du profil, de la session, de la leçon et
  de l'historique ;
- limite l'historique à `maxHistoryTurns` ;
- supprime les tours les plus anciens en premier pour respecter
  `maxInputTokens` ;
- renvoie `CONTEXT_LIMIT_EXCEEDED` si le minimum indispensable dépasse le
  budget.

Le contexte ne contient pas encore de décision pédagogique : celle-ci sera
produite en Phase 5.

---

## 5. Retrieval Manager

`EducationCoreRetrievalManager` appelle `EducationCorePort.search` puis :

- restreint le tuteur aux contenus `LESSON` : les énoncés et surtout les choix
  d'exercices ne sont jamais injectés comme des faits, car un petit modèle peut
  recopier un distracteur comme s'il s'agissait d'une réponse ;
- filtre par langue, statut de validation et score minimum ;
- exclut par défaut les contenus `RECONSTRUCTED` ;
- les autorise si `allowReconstructedContent = true` ;
- déduplique par `passageId` ;
- trie par score décroissant ;
- limite le nombre de passages et le nombre de caractères ;
- construit un `EvidenceBundle` avec `candidatesCount` et `excludedCount`.

L'extrait de leçon est choisi par densité de termes pondérée : un terme rare
comme « menacé » ou « érosion » pèse plus qu'un terme présent partout comme
« lac ». Cela évite de renvoyer l'introduction au lieu du paragraphe qui répond
à la question. Les erreurs de l'Education Core sont propagées telles quelles,
sans invention de contenu.

---

## 6. Prompt Builder

`VersionedPromptBuilder` construit un `PromptBundle` :

- prompt système avec rôle, langue, niveau, stratégie et contraintes ;
- message de contexte pédagogique ;
- message de preuves avec marqueurs `[P1]`, `[P2]`, identifiants de ressource
  et de passage ;
- historique récent avec rôles mappés ;
- message final contenant la demande normalisée de l'élève ;
- format `ResponseFormat.Json("tutor-draft-v1")` ;
- identifiant et version de template ;
- estimation de tokens et refus si le prompt dépasse le budget.

Par défaut, la génération libre en kirundi est refusée avec
`LANGUAGE_NOT_SUPPORTED`. Le validateur fiable n'existe pas encore.

Si aucune preuve n'est disponible, le prompt ordonne explicitement de ne pas
inventer d'explication.

---

## 7. AI Gateway

`CoroutineAiGateway` :

- applique un timeout par tentative ;
- annule explicitement le moteur via `AiEnginePort.cancel` en cas de timeout ;
- effectue une relance configurable (`maxAttempts`, deux par défaut) ;
- renvoie `GENERATION_TIMEOUT` après épuisement des tentatives ;
- propage les erreurs structurées du moteur sans les transformer en succès ;
- propage l'annulation coroutine externe après nettoyage ;
- laisse le streaming en passe-plat pour l'instant.

Le contrat public reste basé sur un tour complet.

---

## 8. Intégration de phase

Le test `CoreTurnPipelineTest` simule un tour complet au niveau des contrats :

```text
StudentInput
  -> InputProcessor
  -> IntentManager
  -> ContextManager
  -> RetrievalManager
  -> PromptBuilder
  -> AI Gateway
  -> GenerationResponse
```

Ce test utilise les faux ports du module `orchestrator:testing`. Il ne crée pas
encore de `TutorTurn` validé : la décision pédagogique, la validation de sortie
et le tableau noir relèvent de la Phase 5.

---

## 9. Vérifications

```bash
./gradlew orchestratorCheck
./gradlew :app:assembleDebug
```

Résultats :

- **43 tests Orchestrateur réussis** ;
- règle de dépendance `checkOrchestratorDependencies` réussie ;
- build Android `assembleDebug` réussi ;
- aucune dépendance Android dans les modules de l'Orchestrateur ;
- `:app` n'est toujours pas branché sur l'Orchestrateur.

Détail des tests ajoutés :

- `InputProcessorTest` : 3 tests ;
- `IntentManagerTest` : 8 tests ;
- `ContextManagerTest` : 5 tests ;
- `RetrievalManagerTest` : 6 tests ;
- `PromptBuilderTest` : 5 tests ;
- `AiGatewayTest` : 5 tests ;
- `CoreTurnPipelineTest` : 1 test.

---

## 10. Ce qui n'est pas encore fait

- Pedagogical Controller et décision pédagogique réelle : Phase 5.
- Response Validator, Lesson Flow Manager et Blackboard Controller : Phase 5.
- Session Manager réel et persistance : livrés en Phase 6.
- Adaptateurs Education Core, AI Engine et Android : Phase 7.
- Branchement du mode Cours sur l'Orchestrateur : Phase 7.
- LLM, STT, TTS et SQLite réels : toujours hors périmètre.

---

## 11. Prochaine étape proposée

Après validation, démarrer la **Phase 5 — intelligence pédagogique** :

- contrôleur pédagogique déterministe ;
- validation de la sortie LLM ;
- gestionnaire de flux de leçon ;
- contrôleur de tableau noir ;
- politiques d'indice, de remédiation et de correction.

Critère de sortie : scénarios pédagogiques testés, y compris réponses
incorrectes, preuves absentes et contenu non validé.
