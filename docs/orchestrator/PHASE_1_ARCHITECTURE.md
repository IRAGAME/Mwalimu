# MWALIMU AI ORCHESTRATOR — Phase 1 : architecture

**Statut :** proposition à valider  
**Périmètre :** conception uniquement — pas d'implémentation fonctionnelle  
**Date :** 3 novembre 2026

---

## 1. Résumé exécutif

MWALIMU AI ORCHESTRATOR est le **coordinateur pédagogique** de l'application. Il ne remplace ni Education Core ni AI Engine. Il transforme une interaction d'élève en un tour pédagogique contrôlé :

1. comprendre l'intention ;
2. charger le contexte utile ;
3. récupérer les ressources validées dans Education Core ;
4. décider d'une stratégie pédagogique déterministe ;
5. préparer un prompt structuré pour AI Engine ;
6. vérifier la réponse produite ;
7. mettre à jour l'état pédagogique et la session ;
8. produire une réponse texte et, si nécessaire, des actions de tableau.

Le principe architectural central est :

> **Le LLM génère du langage ; l'Orchestrateur décide de la pédagogie.**

L'architecture retenue est une **architecture hexagonale** :

- un noyau Kotlin pur, sans Android, sans LLM, sans base de données ;
- des **ports** stables vers Education Core, AI Engine, le stockage de session et le profil élève ;
- des **adaptateurs** fournis par l'application Android et par les équipes Education Core / AI Engine ;
- une politique pédagogique déterministe, testable sans modèle IA réel.

Le LLM est traité comme un **composant non fiable** : sa sortie est validée, citée, limitée et remplacée par un repli déterministe si nécessaire.

---

## 2. Contraintes et qualités attendues

### Contraintes structurantes

- Android, prioritairement des téléphones à **4 Go de RAM** ;
- fonctionnement **offline-first**, sans serveur obligatoire ;
- français comme langue principale, kirundi envisagé ensuite ;
- pas de dépendance à un fournisseur de LLM ;
- reconnaissance vocale et synthèse vocale hors périmètre ;
- évolutivité sans réécriture majeure ;
- testabilité sur JVM sans Android et sans modèle réel.

### Qualités visées

| Qualité | Traduction architecturale |
| --- | --- |
| Exactitude pédagogique | Sources validées, progression déterministe, exercices corrigés par clé/rubrique |
| Résilience | Session sauvegardée avant/après génération, replis déterministes |
| Faible latence | Règles et retrieval avant LLM, contextes bornés, cache mémoire limité |
| Sobriété mémoire | Historique en anneau, preuves limitées, aucun copie de la bibliothèque |
| Testabilité | Ports simulés, noyau pur, décisions explicables et horloge injectée |
| Évolutivité | API versionnée, prompts versionnés, adaptateurs remplaçables |
| Sécurité | Sortie LLM non fiable, actions de tableau en liste blanche, données minimales |

### Non-objectifs explicites

- stocker les programmes ou une copie complète de la bibliothèque ;
- implémenter un LLM, llama.cpp, Ollama ou un moteur TTS/STT ;
- dessiner l'interface Compose ;
- laisser le modèle IA décider seul de la progression ;
- garantir la vérité mathématique par un simple validateur textuel.

---

## 3. Principes d'architecture

1. **Séparation stricte des responsabilités.** Education Core fournit le savoir pédagogique ; AI Engine fournit la génération et la voix ; l'Orchestrateur coordonne.
2. **Politique déterministe autour du modèle.** Les intentions, les stratégies, les transitions de leçon, les exercices et les sessions sont pilotés par des règles explicites.
3. **Sortie du modèle non fiable.** Toute réponse passe par un pipeline de validation avant d'être présentée.
4. **Provenance obligatoire.** Les ressources récupérées conservent leur identifiant, leur statut de validation et leur localisation.
5. **Contexte borné.** L'historique complet n'est jamais envoyé au modèle ; un gestionnaire de fenêtre choisit et résume.
6. **Pas de duplication de la bibliothèque.** L'Orchestrateur ne garde que des identifiants, de courts extraits et des références.
7. **État explicite.** Session, leçon, activité, exercice et tableau sont des machines à états.
8. **Dégradation progressive.** Une panne d'AI Engine ne doit jamais faire perdre une session ; un contenu absent ne doit jamais être inventé.
9. **Ports et adaptateurs.** Le noyau ne connaît ni Android, ni SQLite, ni le fournisseur du modèle.
10. **Observabilité sans fuite de données.** Des événements structurés permettent le diagnostic, sans journaliser les contenus personnels par défaut.

---

## 4. Architecture logique

```mermaid
flowchart TB
    subgraph APP["Application Android / Compose"]
        UI["Écrans et rendu du tableau"]
        AD_EC["Adaptateur Education Core"]
        AD_AI["Adaptateur AI Engine"]
        AD_STORE["Adaptateur de persistance"]
    end

    subgraph ORCH["MWALIMU AI ORCHESTRATOR"]
        API["Public API"]
        PIPE["Pipeline de tour pédagogique"]
        POLICY["Pedagogical Controller"]
        VALID["Response Validator"]
        FLOW["Lesson Flow Manager"]
        BOARD["Blackboard Controller"]
        SESSION["Session Manager"]
    end

    subgraph PORTS["Ports / SPI"]
        EC_PORT["EducationCorePort"]
        AI_PORT["AiEnginePort"]
        STORE_PORT["SessionStorePort"]
        PROFILE_PORT["LearnerProfileStorePort"]
    end

    subgraph EXT["Composants externes"]
        EC["MWALIMU EDUCATION CORE"]
        AI["MWALIMU AI ENGINE"]
        DB[("Stockage local\nSQLite / Room / DataStore")]
    end

    UI --> API
    API --> PIPE
    PIPE --> POLICY
    PIPE --> VALID
    PIPE --> FLOW
    PIPE --> BOARD
    PIPE --> SESSION
    PIPE --> EC_PORT
    PIPE --> AI_PORT
    SESSION --> STORE_PORT
    PIPE --> PROFILE_PORT

    AD_EC -. implémente .-> EC_PORT
    AD_AI -. implémente .-> AI_PORT
    AD_STORE -. implémente .-> STORE_PORT
    AD_STORE -. implémente .-> PROFILE_PORT

    AD_EC --> EC
    AD_AI --> AI
    AD_STORE --> DB

    FLOW --> EC_PORT
    BOARD --> EC_PORT
```

### Vue en couches

| Couche | Contenu | Dépendances autorisées |
| --- | --- | --- |
| Domaine / API | modèles, identifiants, erreurs, événements, contrats publics, ports | aucune dépendance Android ou fournisseur |
| Application interne | Input Processor, Intent Manager, Context Manager, Retrieval, Prompt Builder, AI Gateway, Validator, contrôleurs | domaine/API, coroutines, sérialisation |
| Runtime | composition des composants, configuration, fabriques | noyau interne |
| Adaptateurs | Education Core, AI Engine, stockage Android | API + composants externes |
| Présentation | Compose, rendu du tableau, micro, TTS/STT | runtime, adaptateurs |

### Rôles des composants

| Composant | Responsabilité | Ne doit pas |
| --- | --- | --- |
| Input Processor | normaliser texte, transcription, réponses, navigation, actions de tableau | faire du STT ou prétendre comprendre l'audio |
| Intent Manager | classifier l'intention, proposer une clarification, calculer une confiance | traiter une intention incertaine comme certaine |
| Context Manager | assembler profil, session, historique, erreurs et fenêtre de contexte | envoyer tout l'historique au LLM |
| Pedagogical Controller | choisir explication, exemple, question, indice, pratique, correction, remédiation | laisser le LLM décider seul du parcours |
| Retrieval Manager | interroger Education Core, classer, filtrer, sélectionner les preuves | lire les fichiers internes de Core ou inventer une source |
| Prompt Builder | versionner et assembler les prompts par tâche | coder les prompts dans les classes métier |
| AI Gateway | abstraire la génération, les timeouts, l'annulation et les erreurs | dépendre de llama.cpp, Ollama ou d'un modèle précis |
| Response Validator | vérifier structure, sources, niveau, langue, sécurité, pédagogie | garantir une vérité mathématique par simple analyse de texte |
| Lesson Flow Manager | suivre les activités et faire progresser la leçon | créer un programme pédagogique parallèle |
| Blackboard Controller | produire des actions structurées pour le tableau | dessiner directement l'interface |
| Session Manager | cycle de vie, sauvegarde, reprise, versionnement | stocker une copie de la bibliothèque |
| Public API | façade stable pour l'application | exposer les détails internes du noyau |

---

## 5. Technologies retenues

| Choix | Décision | Justification |
| --- | --- | --- |
| Langage | Kotlin JVM 17 | Compatible Android, coroutines, code partagé testable sur desktop |
| Asynchronisme | Kotlin Coroutines + Flow | Annulation, timeouts, streaming et tests déterministes |
| Sérialisation | kotlinx.serialization JSON | Prompts structurés, sorties LLM, snapshots versionnés, faible surcoût |
| Tests | JUnit 4 + kotlin-test + kotlinx-coroutines-test | Cohérent avec le projet Android ; tests JVM sans Android |
| Flows | Turbine (tests uniquement, optionnel) | Vérification simple des événements et du streaming |
| Persistance | Port `SessionStorePort` | Le noyau ignore SQLite, Room ou DataStore |
| Injection | Composition manuelle via `OrchestratorFactory` | Pas de framework DI lourd dans un composant offline-first |
| Prompts | ressources versionnées `prompts/v1/*.json` | Modifiables et testables indépendamment du code |
| Journalisation | port `OrchestratorLogger` | Aucun couplage à `android.util.Log` ; données sensibles masquées |
| Temps / IDs | ports `Clock` et `IdGenerator` | Tests reproductibles et sessions déterministes |
| Android | aucune dépendance dans `api` et `core` | Test desktop, indépendance et faible couplage |

**Pas de KMP dans la première version.** Le projet cible Android et la JVM de test. Une extraction KMP ultérieure reste possible si le besoin iOS apparaît.

---

## 6. Architecture physique et modules Kotlin

### Recommandation : quatre modules Gradle dédiés

```text
MWALIMU/
├── app/                                  # Android, Compose, adaptateurs, rendu
├── orchestrator/
│   ├── api/                              # contrats publics + ports (pur Kotlin)
│   ├── core/                             # implémentation interne (pur Kotlin)
│   ├── runtime/                          # composition root sans Android
│   └── testing/                          # faux ports, fixtures, scénarios
├── education-core/                       # autre équipe — ne pas modifier ici
└── ai-engine/                            # moteur local — autre équipe
```

Quatre modules suffisent. Créer un module Gradle par composant logique (Input, Intent, etc.) alourdirait inutilement le build Android et ne protégerait pas mieux les frontières. Les frontières internes sont matérialisées par les packages et des tests d'architecture.

### Arborescence détaillée proposée

```text
orchestrator/
├── api/
│   └── src/main/kotlin/bi/mwalimu/orchestrator/
│       ├── api/                          # ConversationApi, LearningApi, ExerciseApi, SessionApi, BlackboardApi
│       ├── model/                        # identifiants, entrées, sorties, intentions, contextes, actions
│       ├── error/                        # OrchestratorError, codes, messages de repli
│       ├── event/                        # événements publics et diagnostics
│       └── spi/                          # EducationCorePort, AiEnginePort, stores, Clock, IdGenerator
│
├── core/
│   └── src/main/
│       ├── kotlin/bi/mwalimu/orchestrator/core/
│       │   ├── input/                    # normalisation, langue, classification d'entrée
│       │   ├── intent/                   # règles, scores, clarification, fallback
│       │   ├── context/                  # profil, session, historique, fenêtre de contexte
│       │   ├── pedagogy/                 # LearningState, stratégies, décisions, adaptation
│       │   ├── retrieval/                # requête, filtrage, ranking, sélection de preuves
│       │   ├── prompt/                   # rendu des templates, budgets, catalogue de prompts
│       │   ├── ai/                       # gateway, timeout, cancellation, parsing
│       │   ├── validation/               # validateurs structure, sources, langue, sécurité
│       │   ├── lesson/                   # navigation, activités, exercices, complétion
│       │   ├── board/                    # construction et validation des actions
│       │   ├── session/                  # cycle de vie, snapshots, reprise
│       │   └── internal/                 # orchestration du pipeline, fabriques internes
│       └── resources/prompts/
│           └── v1/                       # tutor.explain.v1.json, tutor.hint.v1.json, etc.
│
├── runtime/
│   └── src/main/kotlin/bi/mwalimu/orchestrator/runtime/
│       └── OrchestratorFactory.kt        # assemble les ports et la configuration
│
└── testing/
    └── src/main/kotlin/bi/mwalimu/orchestrator/testing/
        ├── fakes/                        # FakeEducationCore, FakeAiEngine, InMemorySessionStore
        ├── fixtures/                     # leçons, exercices, profils, passages
        └── scenarios/                    # scénarios pédagogiques réutilisables
```

### Règles de dépendance

```mermaid
flowchart LR
    APP[":app"] --> RUNTIME[":orchestrator:runtime"]
    APP --> API[":orchestrator:api"]
    RUNTIME --> CORE[":orchestrator:core"]
    CORE --> API
    TEST[":orchestrator:testing"] --> API
    APP --> EDT[":integration:education-core"]
    APP --> AIT[":integration:ai-engine"]
    EDT --> ECP[":education-core:public-api"]
    AIT --> AIP[":ai-engine:public-api"]
    EDT -. implémente .-> PORTS[":orchestrator:api ports"]
    AIT -. implémente .-> PORTS
```

Règles :

1. `api` ne dépend ni de `core`, ni d'Android, ni d'Education Core, ni d'AI Engine.
2. `core` dépend uniquement de `api` et de bibliothèques pures (coroutines, serialization).
3. `runtime` dépend de `core` et `api`.
4. `app` dépend de `runtime` et des adaptateurs ; elle ne doit jamais importer les packages internes de `core`.
5. Education Core et AI Engine ne dépendent jamais de l'Orchestrateur. Les adaptateurs dépendent des deux côtés et font le mapping.
6. `testing` ne doit pas créer de cycle : il expose des faux ports basés sur `api`; les tests de `core` peuvent l'utiliser en `testImplementation`.

### Adaptateurs d'intégration

Deux modules d'intégration sont recommandés à partir de la Phase 7 :

```text
integration/
├── education-core/       # implémente EducationCorePort à partir de l'API publique d'Education Core
├── ai-engine/            # implémente AiEnginePort à partir de l'API publique d'AI Engine
└── android-persistence/  # implémente SessionStorePort / LearnerProfileStorePort avec Room ou SQLite
```

Ils restent hors du noyau. L'application Android est le seul endroit qui connaît à la fois l'interface Compose, les adaptateurs et le câblage concret.

---

## 7. Contrats de domaine essentiels

Les identifiants sont des `value class` pour éviter les mélanges accidentels :

```kotlin
@JvmInline value class StudentId(val value: String)
@JvmInline value class SessionId(val value: String)
@JvmInline value class LessonId(val value: String)
@JvmInline value class ActivityId(val value: String)
@JvmInline value class ExerciseId(val value: String)
@JvmInline value class ResourceId(val value: String)
@JvmInline value class PassageId(val value: String)
@JvmInline value class RequestId(val value: String)
```

### Entrée élève

```kotlin
enum class InputType {
    TEXT,
    VOICE_TRANSCRIPT,
    EXERCISE_ANSWER,
    NAVIGATION,
    BOARD_ACTION,
}

data class StudentInput(
    val inputId: String,
    val studentId: StudentId,
    val sessionId: SessionId,
    val type: InputType,
    val content: String,
    val language: LanguageCode,
    val timestamp: Instant,
    val recognitionConfidence: Float? = null,
    val metadata: Map<String, String> = emptyMap(),
)
```

`InputType.VOICE_TRANSCRIPT` contient uniquement une transcription fournie par AI Engine. L'Orchestrateur ne reçoit jamais d'audio brut.

### Intentions

```kotlin
enum class IntentType {
    ASK_QUESTION,
    EXPLAIN_CONCEPT,
    START_LESSON,
    CONTINUE_LESSON,
    REPEAT_EXPLANATION,
    SIMPLIFY_EXPLANATION,
    GIVE_EXAMPLE,
    START_EXERCISE,
    SUBMIT_ANSWER,
    REQUEST_HINT,
    REQUEST_CORRECTION,
    REQUEST_SUMMARY,
    NAVIGATE_LESSON,
    GENERAL_CONVERSATION,
    UNKNOWN,
}

data class IntentResult(
    val intent: IntentType,
    val confidence: Float,
    val source: IntentSource,
    val candidates: List<IntentCandidate> = emptyList(),
    val clarificationNeeded: Boolean = false,
    val clarificationQuestion: String? = null,
)
```

### Décision pédagogique

```kotlin
enum class PedagogicalStrategy {
    EXPLAIN,
    DEMONSTRATE,
    ASK,
    HINT,
    PRACTICE,
    CORRECT,
    SIMPLIFY,
    REINFORCE,
    REMEDIATE,
    SUMMARIZE,
}

data class PedagogicalDecision(
    val strategy: PedagogicalStrategy,
    val reasonCode: String,
    val targetCompetencyId: String?,
    val difficulty: Difficulty,
    val constraints: PedagogicalConstraints,
    val nextExpectedInput: ExpectedInput?,
)
```

Chaque décision possède un `reasonCode` testable. Exemple : `HINT_AFTER_FIRST_ERROR`, `SIMPLIFY_AFTER_TWO_FAILURES`, `REINFORCE_AFTER_SUCCESS`.

### Preuve pédagogique

```kotlin
enum class ValidationStatus {
    VALIDATED,
    IN_REVIEW,
    RECONSTRUCTED,
    UNVERIFIED,
}

data class EvidencePassage(
    val passageId: PassageId,
    val resourceId: ResourceId,
    val lessonId: LessonId?,
    val title: String,
    val text: String,
    val language: LanguageCode,
    val validationStatus: ValidationStatus,
    val locator: String,
    val score: Double,
    val provenance: String,
)
```

L'Orchestrateur peut utiliser un contenu `VALIDATED` comme référence. Un contenu `IN_REVIEW` doit être signalé. Un contenu `RECONSTRUCTED` n'est jamais présenté comme officiel. Un contenu `UNVERIFIED` est exclu des réponses présentées comme issues du programme.

### Action de tableau

```kotlin
sealed interface BoardAction {
    val actionId: String
    val order: Int
    val source: BoardActionSource

    data class ShowText(val text: String, val style: BoardTextStyle, ...) : BoardAction
    data class WriteText(val text: String, ...) : BoardAction
    data class WriteLetter(val letter: String, val script: String, ...) : BoardAction
    data class WriteSyllable(val syllable: String, ...) : BoardAction
    data class ShowImage(val resourceId: ResourceId, ...) : BoardAction
    data class Highlight(val targetId: String, val color: String, ...) : BoardAction
    data class Underline(val targetId: String, ...) : BoardAction
    data class DrawLine(val points: List<Point>, ...) : BoardAction
    data class ClearBoard(...) : BoardAction
    data class ShowStep(val stepId: String, val title: String, val body: String, ...) : BoardAction
    data class RevealAnswer(val answer: String, ...) : BoardAction
    data class PlayAudio(val resourceId: ResourceId, ...) : BoardAction
    data class WaitForStudent(val prompt: String, ...) : BoardAction
}
```

Les coordonnées sont normalisées entre 0 et 1. Les ressources image/audio sont uniquement des identifiants locaux validés fournis par Education Core. Aucune URL arbitraire n'est acceptée.

---

## 8. Interfaces entre Orchestrator, Education Core et AI Engine

### 8.1 Port Education Core

L'Orchestrateur définit le port dont il a besoin. L'adaptateur Education Core fait le mapping vers l'API publique réelle. Ainsi, le noyau ne dépend jamais des DTO internes ou des fichiers d'Education Core.

```kotlin
interface EducationCorePort {
    suspend fun capabilities(): EducationCoreCapabilities

    suspend fun search(request: CurriculumSearchRequest): CurriculumSearchResult

    suspend fun getLesson(
        lessonId: LessonId,
        language: LanguageCode,
    ): Lesson?

    suspend fun getLessonPlan(
        lessonId: LessonId,
        language: LanguageCode,
    ): LessonPlan?

    suspend fun getExercise(exerciseId: ExerciseId): Exercise?

    suspend fun getResource(resourceId: ResourceId): LearningResource?
}
```

Contrats associés :

```kotlin
data class CurriculumSearchRequest(
    val query: String,
    val filters: CurriculumFilters,
    val language: LanguageCode,
    val limit: Int,
    val includeStatuses: Set<ValidationStatus>,
)

data class CurriculumFilters(
    val country: String? = null,
    val grade: String? = null,
    val subject: String? = null,
    val moduleId: String? = null,
    val lessonId: LessonId? = null,
    val contentTypes: Set<CurriculumContentType> = emptySet(),
    val resourceTypes: Set<ResourceType> = emptySet(),
    val validationStatuses: Set<ValidationStatus> = setOf(ValidationStatus.VALIDATED),
)

enum class CurriculumContentType {
    MODULE, LESSON, EXERCISE, ASSESSMENT, COMPETENCY, RESOURCE,
}

data class CurriculumSearchResult(
    val hits: List<SearchHit>,
    val coreVersion: String,
)

data class SearchHit(
    val passageId: PassageId,
    val resourceId: ResourceId,
    val lessonId: LessonId?,
    val title: String,
    val excerpt: String,
    val score: Double,
    val language: LanguageCode,
    val validationStatus: ValidationStatus,
    val locator: String,
    val provenance: String,
)
```

`Lesson` doit fournir au minimum : objectifs, compétences, activités ordonnées, ressources, exercices, statut de validation et version. L'Orchestrateur ne reconstitue jamais un plan de leçon à partir de zéro.

`Exercise` doit fournir une spécification de correction déterministe :

```kotlin
sealed interface AnswerSpec {
    data class Exact(val accepted: Set<String>) : AnswerSpec
    data class Numeric(val value: Double, val tolerance: Double = 0.0) : AnswerSpec
    data class MultipleChoice(val correctOptionIds: Set<String>) : AnswerSpec
    data class Rubric(val criteria: List<String>) : AnswerSpec
}
```

Pour les réponses libres complexes, l'Orchestrateur ne doit pas inventer une correction automatique. Il utilise une évaluation fournie par Education Core ou demande une validation humaine / un mode dégradé.

### 8.2 Port AI Engine

```kotlin
interface AiEnginePort {
    suspend fun capabilities(): AiCapabilities

    suspend fun generate(request: GenerationRequest): GenerationResponse

    fun stream(request: GenerationRequest): Flow<GenerationChunk>

    suspend fun cancel(requestId: RequestId)
}

data class GenerationRequest(
    val requestId: RequestId,
    val prompt: PromptBundle,
    val parameters: GenerationParameters,
    val locale: LanguageCode,
)

data class PromptBundle(
    val system: String,
    val messages: List<PromptMessage>,
    val responseFormat: ResponseFormat,
    val templateId: String,
    val templateVersion: String,
    val estimatedInputTokens: Int,
)

data class GenerationParameters(
    val maxOutputTokens: Int,
    val temperature: Double,
    val topP: Double,
    val stopSequences: List<String> = emptyList(),
)

data class GenerationResponse(
    val rawText: String,
    val finishReason: FinishReason,
    val modelId: String,
    val usage: TokenUsage,
    val latencyMs: Long,
)

data class AiCapabilities(
    val modelId: String,
    val contextWindowTokens: Int,
    val maxOutputTokens: Int,
    val supportedLanguages: Set<LanguageCode>,
    val supportsJsonMode: Boolean,
    val supportsStreaming: Boolean,
)
```

Le port ne mentionne jamais llama.cpp, Ollama, Qwen ou un format de prompt propriétaire. L'adaptateur AI Engine est le seul à connaître l'implémentation.

**Frontière STT/TTS :** l'application ou AI Engine fournit `VOICE_TRANSCRIPT` à l'Orchestrateur. L'Orchestrateur renvoie `TutorTurn.speechText` ; c'est l'application/AI Engine qui décide de le synthétiser. L'Orchestrateur ne fait aucune reconnaissance ni synthèse vocale.

### 8.3 Ports de persistance

```kotlin
interface SessionStorePort {
    suspend fun load(studentId: StudentId, sessionId: SessionId): SessionSnapshot?
    suspend fun latestFor(studentId: StudentId): SessionSnapshot?
    suspend fun save(snapshot: SessionSnapshot): StoreResult
    suspend fun delete(studentId: StudentId, sessionId: SessionId)
}

interface LearnerProfileStorePort {
    suspend fun get(studentId: StudentId): LearnerProfile?
    suspend fun update(profile: LearnerProfile): StoreResult
}
```

Le snapshot est un DTO sérialisable et versionné, distinct des modèles de domaine. L'adaptateur de stockage peut utiliser SQLite, Room ou DataStore.

### 8.4 API publique

```kotlin
interface MwalimuOrchestrator {
    val conversation: ConversationApi
    val learning: LearningApi
    val exercises: ExerciseApi
    val sessions: SessionApi
    val blackboard: BlackboardApi

    fun events(): Flow<OrchestratorEvent>
}

interface ConversationApi {
    suspend fun process(input: StudentInput): TutorTurn
    suspend fun explain(request: ExplainRequest): TutorTurn
    suspend fun simplify(request: SimplifyRequest): TutorTurn
    suspend fun requestHint(request: HintRequest): TutorTurn
}

interface LearningApi {
    suspend fun startLesson(request: StartLessonRequest): LessonStartResult
    suspend fun continueLesson(sessionId: SessionId): TutorTurn
    suspend fun learningState(sessionId: SessionId): LearningState
    suspend fun completeActivity(request: ActivityCompletionRequest): ActivityResult
}

interface ExerciseApi {
    suspend fun startExercise(request: StartExerciseRequest): ExerciseStartResult
    suspend fun submitAnswer(request: SubmitAnswerRequest): ExerciseResult
    suspend fun requestCorrection(request: CorrectionRequest): TutorTurn
}

interface SessionApi {
    suspend fun create(request: CreateSessionRequest): SessionSnapshot
    suspend fun pause(sessionId: SessionId): SessionSnapshot
    suspend fun resume(request: ResumeSessionRequest): SessionSnapshot
    suspend fun close(sessionId: SessionId)
}

interface BlackboardApi {
    suspend fun getBoardState(sessionId: SessionId): BoardState
    suspend fun getBoardActions(sessionId: SessionId): List<BoardAction>
    suspend fun clearBoard(sessionId: SessionId)
}
```

`TutorTurn` est la sortie principale :

```kotlin
data class TutorTurn(
    val turnId: String,
    val sessionId: SessionId,
    val assistantText: String,
    val speechText: String,
    val strategy: PedagogicalStrategy,
    val citations: List<Citation>,
    val boardActions: List<BoardAction>,
    val suggestions: List<String>,
    val expectedInput: ExpectedInput?,
    val warnings: List<TutorWarning>,
)
```

Une extension de streaming (`Flow<TurnEvent>`) est prévue comme point d'évolution, mais l'API initiale peut rester basée sur un tour complet. Cela simplifie la validation et la persistance.

---

## 9. Contrats internes entre composants

| Composant | Contrat principal | Sortie |
| --- | --- | --- |
| Input Processor | `process(StudentInput): NormalizedInput` | texte normalisé, langue, confiance, type |
| Intent Manager | `detect(NormalizedInput, SessionContext): IntentResult` | intention + confiance + clarification |
| Context Manager | `build(NormalizedInput, IntentResult, SessionSnapshot): TurnContext` | contexte borné et priorisé |
| Pedagogical Controller | `decide(IntentResult, LearningState, LessonContext): PedagogicalDecision` | stratégie + contraintes + raison |
| Retrieval Manager | `retrieve(IntentResult, TurnContext): EvidenceBundle` | passages classés + provenance |
| Prompt Builder | `build(TurnContext, EvidenceBundle, PedagogicalDecision): PromptBundle` | prompt versionné + budget |
| AI Gateway | `generate(PromptBundle): ModelDraft` | texte brut + métadonnées |
| Response Validator | `validate(ModelDraft, EvidenceBundle, PedagogicalDecision, Exercise?): ValidationReport` | réponse acceptée/rejetée + raisons |
| Lesson Flow Manager | `currentActivity`, `advance`, `completeActivity` | état de leçon et activité suivante |
| Blackboard Controller | `buildActions(ValidatedResponse, LessonContext): BoardActionBatch` | actions ordonnées et validées |
| Session Manager | `create`, `save`, `pause`, `resume`, `close` | snapshots et reprise |

Le pipeline ne fait pas de dépendances croisées anarchiques : il est orchestré par un `TurnPipeline` interne qui appelle ces contrats dans l'ordre et gère les replis.

---

## 10. Flux de données

### 10.1 Tour de conversation

```mermaid
sequenceDiagram
    actor E as Élève
    participant APP as App Android
    participant O as Orchestrator
    participant IP as Input Processor
    participant IM as Intent Manager
    participant CM as Context Manager
    participant RM as Retrieval Manager
    participant PC as Pedagogical Controller
    participant PB as Prompt Builder
    participant AI as AI Engine
    participant RV as Response Validator
    participant SM as Session Manager

    E->>APP: texte ou transcription
    APP->>O: process(StudentInput)
    O->>IP: normaliser
    IP-->>O: NormalizedInput
    O->>IM: détecter l'intention
    IM-->>O: IntentResult
    alt intention ambiguë
        O-->>APP: clarification demandée
    else intention fiable
        O->>CM: construire le contexte borné
        CM-->>O: TurnContext
        O->>RM: rechercher les preuves
        RM-->>O: EvidenceBundle
        O->>PC: décider la stratégie
        PC-->>O: PedagogicalDecision
        O->>PB: construire le prompt
        PB-->>O: PromptBundle
        O->>AI: generate
        AI-->>O: GenerationResponse
        O->>RV: valider la réponse
        alt réponse valide
            RV-->>O: ValidationReport OK
            O->>SM: sauvegarder le snapshot
            O-->>APP: TutorTurn + BoardActions
        else réponse invalide
            RV-->>O: ValidationReport KO
            O->>PB: reconstruire avec contraintes
            O->>AI: nouvelle tentative unique
            AI-->>O: réponse corrective
            O->>RV: revalider
            O->>SM: sauvegarder
            O-->>APP: réponse ou repli déterministe
        end
    end
```

### 10.2 Démarrage et progression d'une leçon

```mermaid
sequenceDiagram
    actor E as Élève
    participant APP as App
    participant O as Orchestrator
    participant LF as Lesson Flow
    participant EC as Education Core
    participant PC as Pedagogical Controller
    participant AI as AI Engine
    participant SM as Session Manager

    E->>APP: démarrer la leçon
    APP->>O: startLesson(request)
    O->>SM: créer/charger la session
    O->>LF: charger le plan
    LF->>EC: getLessonPlan(lessonId, langue)
    EC-->>LF: plan validé + activités
    LF->>SM: sauvegarder l'activité courante
    O->>PC: choisir la stratégie d'ouverture
    PC-->>O: EXPLAIN / DEMONSTRATE
    O->>AI: générer l'introduction
    AI-->>O: texte
    O->>SM: sauvegarder
    O-->>APP: TutorTurn + actions de tableau
    E->>APP: réponse ou action suivante
    APP->>O: process(input)
    O->>LF: mettre à jour l'activité
    O->>SM: sauvegarder
```

### 10.3 Soumission et correction d'exercice

```mermaid
sequenceDiagram
    actor E as Élève
    participant O as Orchestrator
    participant LF as Lesson Flow
    participant EC as Education Core
    participant EV as Exercise Evaluator
    participant PC as Pedagogical Controller
    participant AI as AI Engine
    participant RV as Response Validator

    E->>O: submitAnswer(exerciseId, réponse)
    O->>LF: vérifier l'activité en cours
    LF->>EC: getExercise(exerciseId)
    EC-->>LF: énoncé + AnswerSpec + indices
    O->>EV: évaluer la réponse
    EV-->>O: correct / incorrect + erreurs
    O->>PC: choisir la suite
    alt correct
        PC-->>O: REINFORCE + activité suivante
    else incorrect
        PC-->>O: HINT ou REMEDIATE ou CORRECT
    end
    O->>AI: générer l'explication de correction
    AI-->>O: texte
    O->>RV: vérifier la cohérence avec la correction déterministe
    O-->>E: feedback + prochaine étape
```

La correction d'un exercice fermé ne dépend jamais du LLM. Le LLM rédige seulement le feedback.

### 10.4 Reprise de session

```mermaid
flowchart LR
    A[Ouverture de l'application] --> B[Session Manager]
    B --> C{Snapshot disponible ?}
    C -- oui --> D[Charger version + état]
    D --> E{Migration nécessaire ?}
    E -- oui --> F[Migrer le snapshot]
    E -- non --> G[Restaurer leçon, activité, exercice]
    F --> G
    G --> H[Reprendre la session]
    C -- non --> I[Créer une nouvelle session]
    H --> J{AI Engine disponible ?}
    J -- oui --> K[Continuer avec génération]
    J -- non --> L[Continuer la navigation et les exercices avec les ressources locales]
    L --> M[Sauvegarder l'état]
```

### 10.5 Gestion de la fenêtre de contexte

```mermaid
flowchart TB
    A[Profil élève] --> E[Assemblage du contexte]
    B[Session et objectif courant] --> E
    C[Historique récent] --> E
    D[Preuves pédagogiques] --> E
    E --> F[Estimation des tokens]
    F --> G{Dépassement du budget ?}
    G -- non --> H[Contexte final]
    G -- oui --> I[Supprimer les éléments de faible priorité]
    I --> J[Résumer l'historique ancien]
    J --> K[Re-estimer]
    K --> G
    H --> L[Prompt Builder]
```

Priorité de conservation : contraintes de sécurité > consignes pédagogiques > objectif et preuves > derniers tours > résumé > historique ancien.

---

## 11. Gestion des erreurs et replis

```kotlin
enum class OrchestratorErrorCode {
    EDUCATION_CORE_UNAVAILABLE,
    AI_ENGINE_UNAVAILABLE,
    GENERATION_TIMEOUT,
    UNKNOWN_INTENT,
    CONTEXT_LIMIT_EXCEEDED,
    RESOURCE_NOT_FOUND,
    RESPONSE_INVALID,
    LANGUAGE_NOT_SUPPORTED,
    SESSION_NOT_FOUND,
    PEDAGOGICAL_VALIDATION_FAILED,
    CANCELLED,
    INTERNAL_ERROR,
}
```

Chaque erreur expose : code, caractère récupérable, message élève court, action recommandée, cause interne masquée.

| Erreur | Comportement | Session conservée |
| --- | --- | --- |
| `EDUCATION_CORE_UNAVAILABLE` | Utiliser la leçon déjà chargée en mémoire ; sinon expliquer l'indisponibilité sans inventer de contenu | Oui |
| `AI_ENGINE_UNAVAILABLE` | Afficher l'extrait validé, l'indice ou l'exercice local ; proposer de réessayer | Oui |
| `GENERATION_TIMEOUT` | Annuler la génération, une seule relance, puis repli déterministe | Oui |
| `UNKNOWN_INTENT` | Poser une question de clarification avec 2 à 3 options | Oui |
| `CONTEXT_LIMIT_EXCEEDED` | Réduire le contexte, résumer, réessayer une fois | Oui |
| `RESOURCE_NOT_FOUND` | Demander une précision ou proposer un autre chapitre | Oui |
| `RESPONSE_INVALID` | Une régénération contrainte maximum, puis repli | Oui |
| `LANGUAGE_NOT_SUPPORTED` | Répondre en français et signaler la limite | Oui |
| `SESSION_NOT_FOUND` | Proposer la dernière session connue ou en créer une nouvelle | Oui |
| `PEDAGOGICAL_VALIDATION_FAILED` | Revenir à l'étape déterministe de la leçon | Oui |
| `CANCELLED` | Ne rien afficher, conserver l'état | Oui |
| `INTERNAL_ERROR` | Message générique + événement de diagnostic | Oui |

Règle absolue : **la sauvegarde de session est effectuée avant et après l'appel au modèle**. Une panne d'AI Engine ne doit jamais détruire l'état pédagogique.

---

## 12. Sessions et persistance

### Contenu d'un snapshot

- `schemaVersion` ;
- `sessionId`, `studentId` ;
- dates de début, dernière interaction, dernière sauvegarde ;
- statut de session (`ACTIVE`, `PAUSED`, `COMPLETED`) ;
- `lessonId`, `activityId`, `exerciseId` courants ;
- progression et compétences travaillées ;
- `LearningState` ;
- résumé de conversation borné ;
- dernières erreurs et stratégies utilisées ;
- dernières actions de tableau utiles (liste bornée) ;
- `lastInteractionAt`.

### Ce qui n'est pas stocké

- la bibliothèque complète ;
- les ressources intégrales d'Education Core ;
- l'audio brut ;
- les prompts complets par défaut ;
- l'historique illimité.

### Stratégie

- sauvegarde après chaque tour validé ;
- sauvegarde sur `pauseSession` et lors de la mise en arrière-plan Android ;
- sauvegarde atomique côté adaptateur (transaction SQLite ou fichier temporaire puis renommage) ;
- migration des snapshots par version ;
- taille cible inférieure à 256 Ko par session ;
- reprise possible sans AI Engine pour la navigation, les exercices et les ressources déjà chargées.

La progression pédagogique persistante est distincte de la mémoire de conversation. Le résumé de conversation peut être perdu sans perdre la progression.

---

## 13. Budgets de performance

| Élément | Cible initiale |
| --- | --- |
| Prétraitement déterministe d'un tour | < 50 ms |
| Retrieval et ranking (hors latence Core) | < 50 ms |
| Construction du prompt | < 20 ms |
| Validation déterministe | < 20 ms |
| Timeout AI Engine | 20 s configurable |
| Contexte envoyé au modèle | 2 000 à 3 000 tokens selon capacités |
| Passages de preuve | 4 maximum, 2 500 caractères maximum |
| Historique conversationnel | 8 à 12 tours + résumé |
| Actions de tableau par tour | 24 maximum |
| Cache mémoire | 16 plans de leçon / 64 passages maximum |
| Snapshot de session | < 256 Ko |
| Thread principal Android | jamais bloqué par l'Orchestrateur |

Toutes les opérations d'I/O et de génération sont `suspend`. Les implémentations fournissent leurs `CoroutineDispatcher` ; le noyau ne crée pas de threads globaux.

---

## 14. Sécurité, sûreté et qualité pédagogique

- **Injection de prompt :** le texte élève est délimité et étiqueté comme donnée non fiable ; il n'est jamais concaténé dans les instructions système.
- **Actions de tableau :** liste blanche de types, validation des paramètres, aucune URL arbitraire, ressources locales uniquement.
- **Sources :** chaque citation doit référencer un passage réellement récupéré ; une citation inconnue invalide la réponse.
- **Contenus reconstruits :** jamais présentés comme officiels ; mention explicite si utilisés.
- **Langues :** pas d'exemple kirundi inventé. Si aucun validateur fiable n'est disponible, l'Orchestrateur ne prétend pas valider la qualité linguistique.
- **Données personnelles :** identifiants pseudonymes, pas d'audio, pas de journalisation du texte élève par défaut.
- **Âge :** filtre de contenus inadaptés et consignes de ton adaptées au niveau scolaire.
- **Mathématiques :** priorité aux clés de correction et aux étapes fournies par Education Core ; le validateur textuel ne garantit pas la vérité mathématique.
- **Boucles :** maximum une régénération automatique après échec de validation.

---

## 15. Risques techniques et mitigations

| Risque | Impact | Mitigation |
| --- | --- | --- |
| Hallucinations ou erreurs mathématiques | Élevé | Clés de correction déterministes, citations, validation, repli |
| API Education Core instable | Élevé | Port + adaptateur, tests de contrat, versionnement |
| Latence du LLM local | Moyen | Timeout, annulation, réponse partielle, cache de leçon |
| Dépassement de contexte | Moyen | Budget, priorisation, résumé, troncature contrôlée |
| Mémoire limitée sur 4 Go | Moyen | Bornes strictes, pas de copie de bibliothèque, snapshots compacts |
| Intentions ambiguës en français | Moyen | Règles + seuil de confiance + clarification |
| Qualité kirundi non validée | Élevé | Contenus validés uniquement, pas de génération libre |
| Injection de prompt | Élevé | Délimiteurs, instructions séparées, liste blanche d'actions |
| Couplage Android | Moyen | Noyau pur, ports, tests JVM |
| Perte de session | Élevé | Sauvegarde avant/après appel, reprise, stockage atomique |
| Dérive des prompts | Moyen | Templates versionnés, golden tests, revue |
| Complexité multi-modules | Faible/Moyen | Quatre modules seulement, règles de dépendance testées |
| Correction de réponses libres | Moyen | Limiter aux formats fermés ou à une évaluation Core dédiée |
| Confusion STT/TTS | Moyen | Contrat explicite : transcription en entrée, texte à parler en sortie |

---

## 16. Plan de développement progressif

Chaque phase se termine par une validation avant de passer à la suivante.

### Phase 2 — Contrats et modèles

Livrables :

- modèles de domaine et identifiants ;
- ports Education Core, AI Engine, session et profil ;
- API publique ;
- modèles d'intentions, contexte, preuves, validation, tableau ;
- erreurs et événements ;
- fixtures neutres et faux ports ;
- tests de sérialisation et de compatibilité.

Critère de sortie : les contrats compilent sans Android et les faux composants permettent de simuler un tour complet.

### Phase 3 — Initialisation Kotlin

Livrables :

- modules Gradle `api`, `core`, `runtime`, `testing` ;
- configuration Kotlin/JVM 17 ;
- dépendances minimales ;
- règles de dépendance ;
- premiers tests de fumée.

Critère de sortie : build reproductible et aucun cycle de dépendances.

### Phase 4 — Fonctionnalités centrales

Livrables :

- Input Processor ;
- Intent Manager déterministe ;
- Context Manager ;
- Retrieval Manager ;
- Prompt Builder versionné ;
- AI Gateway avec timeout, annulation et fake.

Critère de sortie : tour complet simulé sans Android, avec tests de prompts et de retrieval.

### Phase 5 — Intelligence pédagogique

Livrables :

- Pedagogical Controller ;
- Response Validator ;
- Lesson Flow Manager ;
- Blackboard Controller ;
- politiques d'indice, remédiation et correction.

Critère de sortie : scénarios pédagogiques testés, y compris réponses incorrectes et sources absentes.

### Phase 6 — Sessions et persistance

Livrables :

- Session Manager ;
- snapshots versionnés ;
- store en mémoire et port de stockage ;
- reprise après interruption ;
- gestion structurée des erreurs.

Critère de sortie : reprise d'une leçon sans perte de progression, même avec AI Engine indisponible.

### Phase 7 — Intégration

Livrables :

- adaptateur Education Core ;
- adaptateur AI Engine ;
- adaptateur Android de persistance ;
- câblage dans l'application ;
- tests d'intégration.

Critère de sortie : un tour réel fonctionne avec les composants des autres équipes, ou avec leurs doubles.

### Phase 8 — Validation

Livrables :

- scénarios pédagogiques complets ;
- tests hors ligne ;
- mesures de latence et de mémoire ;
- documentation finale ;
- tests sur appareil modeste.

Critère de sortie : validation sur téléphone cible et documentation à jour.

---

## 17. Décisions à valider avant la Phase 2

1. **Quatre modules Gradle** (`api`, `core`, `runtime`, `testing`) plutôt qu'un module unique ou quinze modules : recommandé.
2. **Ports définis côté Orchestrateur** et adaptateurs côté intégration : recommandé pour ne pas dépendre des DTO internes d'Education Core.
3. **Classification d'intention par LLM désactivée par défaut**, utilisée seulement en repli et avec seuil de confiance : recommandé.
4. **Correction d'exercices fermée et déterministe**, le LLM ne rédige que le feedback : recommandé.
5. **Pas de génération libre en kirundi** tant qu'un validateur fiable n'existe pas : recommandé.
6. **API initiale par tour complet**, streaming ajouté ensuite sans casser le contrat : recommandé.
7. **Persistance des sessions déléguée à l'application Android** via un port, avec snapshots versionnés : recommandé.

---

## 18. Conclusion

Cette architecture place l'Orchestrateur au bon niveau : il est **le cerveau pédagogique déterministe** autour d'un modèle probabiliste. Elle protège les trois ressources critiques du projet — la vérité pédagogique, la session de l'élève et la faible empreinte mémoire — tout en laissant Education Core et AI Engine remplaçables.

La Phase 1 s'arrête ici. La Phase 2 doit maintenant transformer ces décisions en contrats Kotlin compilables, sans implémenter encore les algorithmes pédagogiques.
