# MWALIMU AI ORCHESTRATOR — Phase 3 : initialisation Kotlin

Statut : **Phase 3 livrée, en attente de validation avant la Phase 4**.

Cette phase installe les quatre modules Gradle de l'Orchestrateur, les règles de
dépendance et les premiers tests de fumée. Aucun algorithme pédagogique n'est
implémenté.

---

## 1. Modules créés

| Module | Rôle | Dépendances autorisées |
| --- | --- | --- |
| `:orchestrator:api` | Contrats publics, modèles, ports, erreurs, événements | Aucune dépendance projet |
| `:orchestrator:core` | Noyau pédagogique déterministe, sans Android | `api` |
| `:orchestrator:runtime` | Câblage runtime et implémentations de la façade | `api`, `core` |
| `:orchestrator:testing` | Fixtures neutres et faux ports partagés | `api` |

Les quatre modules sont des modules **Kotlin/JVM 17** purs. Ils ne dépendent ni
d'Android, ni de Compose, ni de SQLite, ni d'un fournisseur LLM.

```text
:orchestrator:api
       ▲
       ├───────────────┬──────────────────┐
       │               │                  │
:orchestrator:core  :orchestrator:testing  │
       ▲                                  │
       │                                  │
:orchestrator:runtime ─────────────────────┘
```

Le module `testing` ne dépend pas de `core` pour éviter un cycle avec les tests
de `core`. Les tests de `core` et de `runtime` peuvent dépendre de `testing` via
leur configuration de test uniquement.

Le module `:app` n'est pas encore relié à l'Orchestrateur. L'intégration Android
reste prévue en Phase 7.

---

## 2. Configuration Gradle

Chaque module utilise :

- le plugin `org.jetbrains.kotlin.jvm` ;
- le plugin `java-library` pour exposer les contrats nécessaires ;
- une toolchain JVM 17 ;
- `kotlinx-coroutines-core` pour les opérations asynchrones ;
- `kotlinx-serialization-json` et le plugin de sérialisation uniquement dans
  `:orchestrator:core`, pour parser le brouillon `tutor-draft-v1` ;
- JUnit 4 et `kotlinx-coroutines-test` uniquement pour les tests.

La racine du projet expose :

```bash
./gradlew orchestratorCheck
```

Cette tâche agrège les tests des quatre modules et vérifie les dépendances
autorisées.

---

## 3. Règle de dépendance automatique

Une tâche Gradle `checkOrchestratorDependencies` inspecte les configurations de
production (`api`, `implementation`, `compileOnly`, `runtimeOnly`) et échoue si
un module dépend d'un module interdit.

Graphe autorisé :

```kotlin
":orchestrator:api"     -> emptySet()
":orchestrator:core"    -> setOf(":orchestrator:api")
":orchestrator:runtime" -> setOf(":orchestrator:api", ":orchestrator:core")
":orchestrator:testing" -> setOf(":orchestrator:api")
```

Cela empêche notamment :

- `api` de dépendre du noyau ou du runtime ;
- `core` de dépendre du runtime ou des fixtures ;
- `runtime` de dépendre des fixtures ;
- toute dépendance circulaire entre les modules.

---

## 4. Fixtures et faux ports

Les fixtures de la Phase 2 ont été déplacées de
`orchestrator/api/src/test` vers `orchestrator/testing/src/main` afin d'être
réutilisables par les tests de `core` et `runtime`.

Contenu :

- `NeutralFixtures` ;
- `FakeEducationCorePort` ;
- `FakeAiEnginePort` ;
- `InMemorySessionStorePort` ;
- `InMemoryLearnerProfileStorePort` ;
- `FixedClock`, `SequentialIdGenerator`, `RecordingLogger`.

Le scénario `ContractTurnScenarioTest` a également été déplacé dans les tests du
module `testing`.

---

## 5. Tests de fumée

| Module | Test | Vérification |
| --- | --- | --- |
| `api` | `ContractSmokeTest` | modèles et résultat structuré |
| `core` | `OrchestratorCoreSmokeTest` | marqueur du noyau et consommation d'un faux port |
| `runtime` | `OrchestratorRuntimeSmokeTest` | runtime → core et fixtures neutres |
| `testing` | `TestingModuleSmokeTest` | stockage en mémoire et fixtures |
| `testing` | `ContractTurnScenarioTest` | tour contractuel avec faux ports |

Total : **10 tests**, tous réussis.

---

## 6. Vérifications

```bash
./gradlew orchestratorCheck
./gradlew :app:assembleDebug
```

Résultats :

- `orchestratorCheck` : réussi ;
- `checkOrchestratorDependencies` : réussi ;
- 10 tests Orchestrateur réussis ;
- build Android `assembleDebug` toujours réussi ;
- aucune dépendance Android ajoutée aux modules de l'Orchestrateur.

---

## 7. Ce qui n'est pas encore fait

- Input Processor, Intent Manager, Context Manager, Retrieval Manager,
  Prompt Builder et AI Gateway : Phase 4.
- Pedagogical Controller, Response Validator, Lesson Flow Manager et Blackboard
  Controller : Phase 5.
- Session Manager réel et DTO de persistance : livrés en Phase 6.
- Adaptateurs Education Core, AI Engine et Android : Phase 7.
- Branchement du mode Cours sur l'Orchestrateur : Phase 7.
- LLM, STT, TTS et SQLite réels : toujours hors périmètre à ce stade.

---

## 8. Prochaine étape proposée

Après validation, démarrer la **Phase 4 — fonctionnalités centrales** :

- Input Processor ;
- Intent Manager déterministe ;
- Context Manager ;
- Retrieval Manager ;
- Prompt Builder versionné ;
- AI Gateway avec timeout, annulation et fake.

Critère de sortie : un tour complet simulé sans Android, avec tests de prompts
et de retrieval, sans encore brancher de LLM réel.
