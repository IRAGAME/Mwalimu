# MWALIMU AI ORCHESTRATOR — Phase 5 : intelligence pédagogique

Statut : **Phase 5 validée ; Phase 6 livrée, en attente de validation avant
la Phase 7.** Voir `PHASE_6_SESSIONS_PERSISTENCE.md`.

Cette phase ajoute la politique pédagogique déterministe, la correction des
exercices, le parseur et le validateur de réponse, le flux de leçon et le
contrôleur de tableau noir. Le runtime de session et l'intégration Android
restent hors périmètre.

---

## 1. Composants ajoutés

| Composant | Interface | Implémentation | Rôle |
| --- | --- | --- | --- |
| Contrôleur pédagogique | `PedagogicalController` | `DeterministicPedagogicalController` | choisir stratégie, contraintes et prochaine entrée |
| Correcteur d'exercices | `ExerciseEvaluator` | `DeterministicExerciseEvaluator` | corriger les exercices fermés |
| Parseur de brouillon | `TutorDraftParser` | `JsonTutorDraftParser` | lire le JSON `tutor-draft-v1` |
| Validateur de réponse | `ResponseValidator` | `DeterministicResponseValidator` | accepter, relancer ou basculer vers la source |
| Flux de leçon | `LessonFlowManager` | `DeterministicLessonFlowManager` | démarrer et faire avancer les activités |
| Tableau noir | `BlackboardController` | `DeterministicBlackboardController` | produire les actions de tableau |

Les composants sont dans `orchestrator/core`, restent testables sans Android et
ne dépendent d'aucun fournisseur LLM.

---

## 2. Contrôleur pédagogique

Le LLM ne choisit jamais le parcours. La stratégie est choisie avant la
génération, à partir de l'intention, du profil, de la session et de
l'évaluation d'exercice.

Règles principales :

- question ou explication → `EXPLAIN`, avec citation obligatoire ;
- demande de simplification → `SIMPLIFY`, difficulté `SUPPORTED` ;
- demande d'exemple → `DEMONSTRATE` ;
- demande d'indice → `HINT`, sans révéler la solution ;
- réponse correcte → `REINFORCE`, sans citation obligatoire ;
- première réponse incorrecte → `HINT` ;
- deuxième réponse incorrecte → `REMEDIATE`, avec exemple et explication simplifiée ;
- réponse incorrecte à la limite (3e tentative par défaut) → `CORRECT` avec
  révélation de la solution ;
- réponse ouverte → `ASK` avec revue manuelle, jamais traitée comme fausse ;
- intention inconnue → `ASK` de clarification.

La difficulté baisse si la compétence est une difficulté connue et monte si la
maîtrise dépasse le seuil configuré. Le numéro de tentative utilisé par la
politique vient de `AnswerEvaluation.attemptNumber`. La Phase 6 le persiste via
`SessionLearningStateUpdater` ; le pipeline de tour devra le fournir en Phase 7.

---

## 3. Correction des exercices

`DeterministicExerciseEvaluator` gère :

- `AnswerSpec.Exact` : casse et accents configurables ;
- `AnswerSpec.Numeric` : virgule décimale, tolérance et unité tolérée ;
- `AnswerSpec.MultipleChoice` : identifiant d'option ou texte de l'option,
  sélection multiple séparée par virgule ou point-virgule ;
- `AnswerSpec.Rubric` : jamais noté automatiquement, étiquette
  `manual_review_required`.

Les étiquettes sont centralisées dans `ExerciseEvaluationTags` afin d'éviter
les chaînes libres entre le correcteur et le contrôleur.

Une option inconnue rend la réponse incorrecte, même si une bonne option est
aussi présente.

---

## 4. Parseur et validateur

`JsonTutorDraftParser` :

- lit le schéma `tutor-draft-v1` ;
- tolère les clôtures Markdown et le texte autour de l'objet JSON ;
- ignore les champs inconnus ;
- normalise les étapes vides et la confiance ;
- renvoie `RESPONSE_INVALID` si le JSON est illisible.

`DeterministicResponseValidator` vérifie :

- structure : réponse non vide, taille maximale, nombre d'étapes ;
- sécurité : formulations interdites, avec sévérité `CRITICAL` ;
- langue : génération libre en kirundi refusée par défaut ;
- preuves : citation obligatoire si demandée, résolution de la ressource et du
  passage, statut autorisé, citation réellement présente dans l'extrait ;
- pédagogie : budget de mots et de phrases, fuite de solution, question de
  suivi, exemple attendu et confiance faible.

Le validateur ne réécrit jamais la réponse. Il produit :

- `ACCEPT` avec `ValidatedResponse` et citations résolues ;
- `RETRY_WITH_CONSTRAINTS` si l'erreur est récupérable ;
- `FALLBACK_TO_SOURCE` si la preuve manque ou est invalide ;
- `REJECT` pour un contenu critique.

Un contenu `RECONSTRUCTED` est refusé par défaut, comme dans le retrieval.

---

## 5. Flux de leçon

`DeterministicLessonFlowManager` :

- démarre sur la première activité du plan ;
- impose l'ordre des activités ;
- refuse de sauter l'activité courante ;
- rend la répétition d'une activité déjà terminée idempotente ;
- expose l'activité courante et la suivante ;
- termine la leçon quand toutes les activités sont complétées.

Les règles de complétion pédagogique et l'évaluation des exercices restent
séparées : le flux ne fait que suivre le plan.

---

## 6. Tableau noir

`DeterministicBlackboardController` transforme une réponse validée en
`BoardActionBatch` :

- `ClearBoard` système en premier ;
- titre de leçon depuis `LESSON_CONTENT` ;
- étapes depuis le brouillon validé, source `MODEL` ;
- `RevealAnswer` uniquement pour une correction autorisée ;
- `WaitForStudent` si une réponse est attendue ;
- respect de `maxBoardActions`, en conservant l'attente élève.

Les actions dépendent de `PedagogicalConstraints.allowedBoardActions`. Aucun
contenu brut du modèle n'est utilisé avant validation.

---

## 7. Scénario de bout en bout

`PedagogicalTurnPipelineTest` exécute :

```text
StudentInput
  -> InputProcessor
  -> IntentManager
  -> ContextManager
  -> RetrievalManager
  -> PedagogicalController
  -> PromptBuilder
  -> AI Gateway
  -> JsonTutorDraftParser
  -> ResponseValidator
  -> BlackboardController
  -> BoardActionBatch
```

Le test utilise un faux AI Engine qui renvoie un JSON valide et un faux
Education Core. Aucun Android, modèle réel, STT ou TTS n'est nécessaire.

---

## 8. Vérifications

```bash
./gradlew orchestratorCheck
./gradlew :app:assembleDebug
```

Résultats :

- **96 tests Orchestrateur réussis** ;
- règle de dépendance `checkOrchestratorDependencies` réussie ;
- build Android `assembleDebug` réussi ;
- `kotlinx-serialization-json` ajouté uniquement au noyau pour le parseur ;
- aucune dépendance Android dans les modules de l'Orchestrateur ;
- `:app` n'est toujours pas branché sur l'Orchestrateur.

Tests Phase 5 ajoutés :

- `ExerciseEvaluatorTest` : 8 tests ;
- `PedagogicalControllerTest` : 12 tests ;
- `TutorDraftParserTest` : 6 tests ;
- `ResponseValidatorTest` : 13 tests ;
- `LessonFlowManagerTest` : 8 tests ;
- `BlackboardControllerTest` : 5 tests ;
- `PedagogicalTurnPipelineTest` : 1 test.

---

## 9. Ce qui n'est pas encore fait

- Session Manager réel, mise à jour de `SessionSnapshot` et persistance :
  livrés en Phase 6.
- DTO de persistance et migrations : livrés en Phase 6.
- Runtime `MwalimuOrchestrator` complet : Phase 7.
- Adaptateurs Education Core, AI Engine et Android : Phase 7.
- Branchement du mode Cours sur l'Orchestrateur : Phase 7.
- LLM, STT, TTS et SQLite réels : volontairement absents.
- Détection automatique de la langue de sortie : non implémentée. Le blocage
  du kirundi repose sur la langue d'entrée et sur la politique de prompt et de
  validation ; un détecteur fiable reste nécessaire avant la génération libre
  en kirundi.

---

## 10. Suite

La **Phase 6 — sessions et persistance** a été livrée après validation de la
Phase 5 : gestionnaire de session, mises à jour bornées, DTO JSON versionnés,
migrations, reprise après redémarrage et stratégie de secours.

Après validation de la Phase 6, démarrer la **Phase 7 — intégration** :
adaptateurs Education Core, AI Engine et persistance Android, façade complète et
branchement du mode Cours.

Critère de sortie de la Phase 6 : une session peut être créée, mise à jour,
sauvegardée et reprise sans Android, avec des tests de sérialisation et de
migration. Ce critère est couvert par les 129 tests de l'Orchestrateur.
