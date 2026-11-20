# MWALIMU AI ORCHESTRATOR — Phase 2 : contrats et modèles

Statut : **Phase 2 livrée, en attente de validation avant la Phase 3**.

Ce document décrit les contrats Kotlin créés après validation des sept choix
d'architecture de la Phase 1. Aucun algorithme pédagogique, aucun appel réel au
LLM et aucune intégration Android n'ont été ajoutés.

---

## 1. Périmètre réalisé

### Module compilable

Un module Kotlin/JVM pur a été initialisé pour rendre les contrats compilables
et testables sans Android :

```text
orchestrator/api
```

Le prototype `:app` ne dépend pas encore de ce module. Le build Android reste
donc indépendant.

> La Phase 3 complétera les modules `core`, `runtime` et `testing`. Le module
> `api` a été créé dès maintenant uniquement pour vérifier que les contrats
> compilent et que les faux ports peuvent simuler un tour.

### Contrats et modèles ajoutés

| Domaine | Principaux fichiers |
| --- | --- |
| Identifiants typés | `model/Identifiers.kt` |
| Langue, provenance, statuts, enums partagés | `model/Common.kt` |
| Entrée et normalisation | `model/Input.kt` |
| Intentions | `model/Intent.kt` |
| Profil, contexte de tour, historique | `model/Context.kt` |
| État pédagogique et décision | `model/Pedagogy.kt` |
| Leçons, objectifs, plans, activités | `model/Lesson.kt` |
| Exercices, réponses, hints, évaluation | `model/Exercise.kt` |
| Recherche Education Core et ressources | `model/EducationCore.kt` |
| Preuves et extraits | `model/Retrieval.kt` |
| Prompt et génération | `model/Generation.kt` |
| Brouillon LLM et validation | `model/Validation.kt` |
| Tour de tuteur et requêtes/résultats publics | `model/Tutoring.kt` |
| Tableau noir | `model/Blackboard.kt` |
| Session et snapshot | `model/Session.kt` |
| Configuration | `model/Configuration.kt` |
| Erreurs et résultat structuré | `error/OrchestratorError.kt` |
| Événements | `event/OrchestratorEvent.kt` |
| Ports Education Core / AI Engine | `spi/EducationCorePort.kt`, `spi/AiEnginePort.kt` |
| Ports session / profil / support | `spi/PersistencePorts.kt`, `spi/SupportPorts.kt` |
| Façade et sous-API | `api/MwalimuOrchestrator.kt` |

### API publique

La façade `MwalimuOrchestrator` expose cinq sous-API :

- `conversation` : tour libre, explication, simplification, indice ;
- `learning` : démarrage et poursuite de leçon, état pédagogique, activité ;
- `exercises` : démarrage, soumission, correction ;
- `sessions` : création, lecture, dernière session, pause, reprise, fermeture ;
- `blackboard` : état, actions et nettoyage du tableau.

Toutes les opérations asynchrones renvoient :

```kotlin
OrchestratorResult<T>
```

avec soit `Success`, soit `Failure(OrchestratorError)`. Les erreurs ne sont donc
pas uniquement transportées par des exceptions.

### Ports

- `EducationCorePort` : capacités, recherche, leçon, plan, exercice, ressource.
- `AiEnginePort` : capacités, génération complète, streaming, annulation.
- `SessionStorePort` : chargement, dernière session, sauvegarde, suppression.
- `LearnerProfileStorePort` : lecture et mise à jour du profil.
- `Clock`, `IdGenerator`, `OrchestratorLogger` : dépendances de support
  injectables, sans Android.

Aucun de ces contrats ne dépend d'un fournisseur LLM, de SQLite, de Room, de
STT ou de TTS.

### Fixtures et faux ports

> Mise à jour Phase 3 : ces fixtures ont été déplacées vers le module
> `orchestrator/testing` pour être réutilisables par les tests de `core` et
> `runtime`.

Les éléments suivants servent uniquement aux tests :

- `NeutralFixtures` : leçon, plan, exercice, profil, session, preuve et tour
  neutres ;
- `FakeEducationCorePort` ;
- `FakeAiEnginePort` ;
- `InMemorySessionStorePort` ;
- `InMemoryLearnerProfileStorePort` ;
- `FixedClock`, `SequentialIdGenerator`, `RecordingLogger` ;
- `ContractTurnScenarioTest` : simule un tour complet au niveau des contrats
  (recherche Core → génération → brouillon validé → tour → sauvegarde session).

---

## 2. Décisions de contrat

### 2.1 Résultat explicite plutôt que exceptions

`OrchestratorResult` est utilisé dans l'API publique et dans les ports. Cela
permet à l'application Android de traiter les erreurs de manière exhaustive et
de distinguer les erreurs récupérables des erreurs définitives.

Chaque `OrchestratorError` contient :

- un `OrchestratorErrorCode` ;
- un indicateur `recoverable` ;
- une clé de message localisable (`userMessageKey`) ;
- une `RecoveryAction` recommandée ;
- un message de diagnostic optionnel ;
- un délai de reprise optionnel.

### 2.2 API par tour complet

`ConversationApi.process()` et les autres opérations renvoient un `TutorTurn`
complet. Le streaming reste limité au port `AiEnginePort` pour l'instant. Le
contrat public pourra exposer un flux plus tard sans casser l'API par tour.

### 2.3 LLM non fiable et sortie séparée

Le LLM ne produit pas directement un `TutorTurn`. Il produit un `TutorDraft`
(brut, potentiellement invalide), puis un `ValidatedResponse` est construit
après vérification. Les citations finales sont des `Citation` résolues, pas des
identifiants bruts fournis par le modèle.

Les actions du tableau sont modélisées dans `BoardAction`. Pour la première
version, elles sont construites par le contrôleur déterministe à partir du
contenu validé et de la leçon ; la source `MODEL` est réservée pour une
extension future.

Le contrat de sortie du LLM est désormais formalisé dans
`docs/ai/AI_ENGINE_CONTRACT.md`, avec le schéma JSON
`ai/engine/contracts/tutor-draft-v1.schema.json` et l'objet Kotlin
`TutorDraftContract`.

### 2.4 État de session et persistance

`SessionSnapshot` est le modèle public versionné de l'état de session. Il
contient l'état pédagogique, les derniers tours, la progression et les dernières
actions du tableau. Le stockage concret pourra le mapper vers un DTO de
persistance dédié.

Les modèles de domaine ne sont pas annotés `@Serializable`. Les DTO de
persistance et les tests de sérialisation ont été ajoutés en Phase 6, dans le
runtime, pour ne pas coupler le noyau au format de stockage.

### 2.5 Education Core découplé

`EducationCorePort` définit ses propres modèles de requête et de réponse. Il
n'importe aucun DTO interne de l'Education Core. L'adaptateur de la Phase 7
sera chargé de la traduction.

### 2.6 Langues

`LanguageCode` est une value class BCP-47 avec les constantes `FRENCH`,
`KIRUNDI` et `ENGLISH`. Le français reste la langue par défaut de la
configuration. Aucune génération libre en kirundi n'est prévue tant qu'un
validateur fiable n'existe pas.

---

## 3. Vérifications effectuées

```bash
./gradlew :orchestrator:api:test
./gradlew :app:assembleDebug
```

Résultats :

- compilation Kotlin/JVM du module `api` réussie ;
- 4 tests réussis, dont le scénario de tour contractuel avec faux ports ;
- build Android `assembleDebug` réussi ;
- aucune dépendance Android ajoutée au module de contrats.

---

## 4. Ce qui n'est pas encore fait

- Algorithmes de classification d'intention, de contexte, de retrieval et de
  décision pédagogique : Phase 4 et Phase 5.
- Modules `core`, `runtime` et `testing` : Phase 3.
- DTO de persistance, annotations de sérialisation et tests de round-trip :
  livrés en Phase 6.
- Adaptateurs Education Core, AI Engine et Android : Phase 7.
- Intégration du mode Cours avec l'Orchestrateur : après stabilisation du
  runtime.
- LLM, STT, TTS et SQLite réels : toujours volontairement hors périmètre.

---

## 5. Points à valider avant la Phase 3

1. Le module `api` peut-il rester un module Kotlin/JVM pur, sans dépendance
   Android, et `:app` ne l'inclure qu'en Phase 7 ?
2. L'API doit-elle continuer à renvoyer `OrchestratorResult<T>` plutôt que des
   exceptions pour les erreurs attendues ?
3. `SessionSnapshot` peut-il rester le modèle public de session, avec un DTO de
   persistance séparé en Phase 6 ?
4. Le contrôleur du tableau noir doit-il construire les `BoardAction` de façon
   déterministe en v1, la source `MODEL` restant réservée ?
5. `LanguageCode` en value class BCP-47 est-il suffisant, ou faut-il une enum
   fermée pour empêcher les locales non supportées ?
6. Les citations du brouillon LLM doivent-elles rester des identifiants
   textuels avant résolution par le validateur ?
7. La sérialisation peut-elle être reportée à la Phase 6 avec les DTO de
   persistance, plutôt que d'annoter les modèles de domaine dès maintenant ?

---

## 6. Prochaine étape proposée

Après validation de ces points, démarrer la **Phase 3 — initialisation Kotlin** :

- créer `orchestrator:core`, `orchestrator:runtime` et `orchestrator:testing` ;
- configurer les dépendances et les règles de dépendance ;
- ajouter les tests de fumée et de compatibilité des modules ;
- vérifier qu'aucun cycle n'existe entre `api`, `core`, `runtime` et
  `testing` ;
- ne pas encore implémenter les algorithmes de la Phase 4.
