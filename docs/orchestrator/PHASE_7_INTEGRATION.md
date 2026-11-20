# MWALIMU AI ORCHESTRATOR — Phase 7 : intégration

Statut : **Phase 7 livrée, en attente de validation avant la Phase 8**.

Cette phase branche l'Orchestrateur sur l'application Android avec des
adaptateurs réels disponibles ou, lorsque le composant n'existe pas encore, des
doubles explicitement identifiés. Le noyau pédagogique reste inchangé et
déterministe : le LLM ne contrôle ni le parcours, ni la correction.

---

## 1. Périmètre livré

| Élément | Emplacement | Statut |
| --- | --- | --- |
| Adaptateur Education Core | `orchestrator/runtime/.../integration/EducationCoreAdapter.kt` | réel, testé |
| Adaptateur AI Engine de démonstration | `ai/engine/.../DeterministicSourceAiEngine.kt` | double source-backed |
| Moteur Qwen embarqué | `ai/android/.../OnDeviceAiEngine.kt` | réel, llama.cpp + GGUF dans l'APK |
| Adaptateur de test Ollama | `ai/engine/.../OllamaAiEngine.kt` | test/développement, non câblé |
| Façade applicative | `orchestrator/runtime/.../DefaultMwalimuOrchestrator.kt` | réelle, testée |
| Persistance SQLite des sessions | `app/.../orchestrator/SqliteSessionStore.kt` | réelle, compilée |
| Profil élève SharedPreferences | `app/.../orchestrator/AndroidLearnerProfileStore.kt` | réel, compilé |
| Journalisation Logcat | `app/.../orchestrator/AndroidOrchestratorLogger.kt` | réelle |
| Source de contenu de l'application | `app/.../content/LearningContentSource.kt` | frontière réelle |
| Contenu Education Core | `app/.../content/EducationCoreContentSource.kt` | réel, lit `BI-G8-MAT-001` |
| Contenu de repli | `app/.../content/DemoMathContentSource.kt` | démonstration locale |
| Double de démonstration | `app/.../content/DemoMathEducationCorePort.kt` | tests uniquement |
| Passerelle UI ↔ Orchestrateur | `app/.../orchestrator/TutorSessionController.kt` | réelle, testée |
| Câblage de l'écran Tuteur | `app/.../ui/screens/TutorScreen.kt` | branché |
| Conteneur applicatif | `app/.../MwalimuApp.kt` | branché |

Le contenu mathématique de démonstration est marqué `RECONSTRUCTED`. Il est
autorisé uniquement parce que `OrchestratorConfig.allowReconstructedContent =
true` est activé explicitement dans l'application. Il n'est jamais présenté
comme `VALIDATED` ou `PUBLISHED`.

---

## 2. Adaptateur Education Core

`EducationCoreAdapter` implémente `EducationCorePort` au-dessus du vrai
`DefaultEducationCore` et de son `FilesystemContentSource` :

- capacités, leçons, plans, exercices et ressources ;
- recherche avec filtres de langue, module, leçon, niveau et statut ;
- conservation des identifiants et de la provenance ;
- index exercice → leçon pour les retours de correction ;
- refus structuré des ressources et leçons absentes ;
- aucun relèvement automatique de `DRAFT` ou `RECONSTRUCTED`.

Les tests d'intégration utilisent les assets réels
`app/src/main/assets/education`. Ils vérifient notamment que :

- la leçon `KIR-G1-001` reste `RECONSTRUCTED` ;
- un exercice ouvert reste `AnswerSpec.Rubric`, jamais noté comme faux ;
- la recherche par défaut ne retourne rien, car aucun contenu n'est `VALIDATED` ;
- la recherche retourne bien le contenu reconstruit lorsque les filtres
  l'autorisent explicitement ;
- les ressources absentes produisent des erreurs structurées.

Limite assumée : les assets Education Core actuels sont des squelettes de
kirundi `DRAFT`/`RECONSTRUCTED`. L'adaptateur est réel, mais le contenu n'est
pas encore publiable.

---

## 3. Adaptateurs AI Engine

### 3.1 Moteur Qwen embarqué

`OnDeviceAiEngine`, dans `:ai:android`, implémente `AiEnginePort` au-dessus de
llama.cpp et d'un GGUF livré dans les assets :

- modèle Qwen2.5-0.5B-Instruct Q4_K_M (491 400 032 octets) ;
- AAR `net.ladenthin:llama-android:6.0.0` vendorisé (`arm64-v8a`, `x86_64`) ;
- copie unique du GGUF dans `filesDir/models/`, avec fichier `.part` et
  vérification de taille ;
- préchargement au démarrage via `prepare()` ;
- chat avec le template Qwen (`ChatRequest`) et schéma JSON
  (`InferenceParameters.withJsonSchema`) ;
- contexte 4 096 tokens, sortie 64 à 384 tokens, température 0.2 ;
- citations limitées aux identifiants réellement présents dans les preuves ;
- aucun accès réseau : l'APK ne déclare pas la permission `INTERNET` ;
- erreurs structurées vers l'Orchestrateur ; le validateur et le fallback
  restent inchangés.

Le chat natif ne fournit pas de jeton d'annulation. `cancel(requestId)` marque
la requête et ignore son résultat ; le timeout de la passerelle et le fallback
source restent la protection principale.

### 3.2 Adaptateur de test Ollama

`OllamaAiEngine`, dans `:ai:engine`, reste un adaptateur de test/développement
au-dessus de l'API locale `/api/chat` d'Ollama :

- modèle par défaut `qwen2.5-0.5b-q4km:latest` ;
- endpoint `http://localhost:11434`, via `adb reverse` s'il est utilisé ;
- HTTP local avec `HttpURLConnection` ;
- schéma `tutor-draft-v1` transmis via `format` ;
- timeout, annulation et erreurs structurées.

Il n'est plus construit dans `AppContainer` et ne fait pas partie du chemin
d'exécution de l'APK.

### 3.3 Double source-backed

`DeterministicSourceAiEngine`, dans le module `:ai:engine`, reste un double, pas
un LLM :

- il lit uniquement les preuves présentes dans le prompt ;
- il reprend un extrait de la première preuve ;
- il émet la citation correspondante au format `tutor-draft-v1` ;
- il ne génère pas de règle, d'exemple ou de source inventée ;
- sans preuve, il refuse d'expliquer et propose de reformuler ;
- les intentions sociales (`bonjour`, `merci`, etc.) restent des réponses
  courtes sans citation.

Le `ResponseValidator` et le `PedagogicalController` restent seuls juges de la
recevabilité d'un tour. Aucun moteur ne remplace l'AI Engine de production
embarqué.

Le contrat de sortie du LLM est décrit dans
`docs/ai/AI_ENGINE_CONTRACT.md` et dans
`ai/engine/contracts/tutor-draft-v1.schema.json`. Le prompt injecte ce contrat,
et `AiCapabilities.supportedResponseSchemas` permet à un moteur de déclarer
qu'il le respecte. Les contraintes de décodage sont partagées par
`TutorDraftSchema` entre le moteur embarqué et l'adaptateur Ollama.

---

## 4. Façade et pipeline

`DefaultMwalimuOrchestrator` expose :

```kotlin
orchestrator.conversation
orchestrator.learning
orchestrator.exercises
orchestrator.sessions
orchestrator.blackboard
```

Le pipeline d'un tour reste le pipeline déterministe validé en Phase 5 :

```text
StudentInput
  → normalisation
  → intention
  → contexte borné
  → retrieval Education Core
  → décision pédagogique déterministe
  → prompt versionné
  → AI Engine ou fallback source
  → parsing JSON
  → validation de réponse
  → tableau noir
  → mise à jour de session et du profil
```

La correction des exercices fermés est effectuée par
`DeterministicExerciseEvaluator`. L'AI Engine ne reçoit que la rédaction du
feedback. Une réponse ouverte marquée `manual_review_required` reste orientée
vers une revue humaine et peut produire `ExerciseNextAction.MANUAL_REVIEW`.

Le fallback source est utilisé lorsque l'AI Engine est indisponible. Si aucune
preuve n'est disponible, le tour renvoie une réponse prudente avec
`SOURCE_UNAVAILABLE`, sans inventer de contenu.

---

## 5. Persistance Android

### Sessions

`MwalimuDatabase` passe au schéma SQLite `4`. La base applicative ne stocke que
la progression locale et les sessions de l'Orchestrateur ; le contenu
pédagogique et l'historique de chat n'y sont plus dupliqués. La migration
supprime les anciennes tables `chapters`, `quiz_questions` et `chat_messages`,
puis réécrit les anciens identifiants `math8-*` de `quiz_attempts` vers
`MAT-G8-*` pour conserver les résultats existants.

```text
orchestrator_sessions(
    session_id TEXT PRIMARY KEY,
    student_id TEXT NOT NULL,
    status TEXT NOT NULL,
    updated_at INTEGER NOT NULL,
    last_interaction_at INTEGER NOT NULL,
    payload TEXT NOT NULL
)

quiz_attempts(
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    chapter_id TEXT NOT NULL,
    score INTEGER NOT NULL,
    total INTEGER NOT NULL,
    created_at INTEGER NOT NULL
)

study_sessions(
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    started_at INTEGER NOT NULL,
    ended_at INTEGER NOT NULL,
    minutes INTEGER NOT NULL
)
```

Les résultats de quiz sont enregistrés par l'application après l'écran Quiz.
L'écran Progrès et les cartes de chapitre relisent ces résultats locaux ;
l'Orchestrateur n'est pas responsable de la progression applicative. Le quiz
utilise `DeterministicExerciseEvaluator` via ses identifiants de choix stables,
y compris pour les questions de démonstration sans identifiants explicites.

`SqliteSessionStore` implémente `SessionStorePort` :

- `load` vérifie l'élève avant de décoder ;
- `find` permet la reprise par identifiant ;
- `latestFor` ne retourne que les sessions `ACTIVE` ou `PAUSED` ;
- `save` utilise le codec JSON versionné et écrit le statut et les dates dans
  les colonnes d'index ;
- les opérations SQLite sont exécutées sur `Dispatchers.IO` ;
- les erreurs sont converties en `OrchestratorErrorCode.PERSISTENCE_FAILED`.

`JsonSessionSnapshotCodec` sert à la fois au stockage et de
`SessionSnapshotSizer` pour la compaction du gestionnaire.

### Profil élève

`AndroidLearnerProfileStore` stocke un profil JSON minimal dans
`SharedPreferences` :

- identité, niveau et langue ;
- maîtrise par compétence ;
- points forts et difficultés ;
- préférences d'explication ;
- date de mise à jour.

Aucun profil n'est créé avant le premier besoin : l'Orchestrateur fabrique un
profil par défaut à partir de la session, puis le persiste après une évaluation
qui produit une preuve d'apprentissage.

### Journalisation

`AndroidOrchestratorLogger` écrit les événements de l'Orchestrateur dans Logcat
sous le tag `MWALIMU-ORCH`. Les attributs journalisés sont des identifiants, des
types et des compteurs ; aucune question ou réponse complète n'est ajoutée au
journal.

---

## 6. Câblage de l'application

`AppContainer` assemble :

```text
createEducationCore(application)       // DefaultEducationCore sur assets
  ├→ EducationCoreContentSource        // mapping vers les écrans
  │    └→ DemoMathContentSource        // repli local seulement
  └→ EducationCoreAdapter              // port de l'Orchestrateur

MwalimuDatabase
  + JsonSessionSnapshotCodec
  + SqliteSessionStore
  + AndroidLearnerProfileStore
  + DeterministicSessionManager
  + OnDeviceAiEngine (:ai:android)     // Qwen embarqué, llama.cpp
  + DefaultMwalimuOrchestrator
  + TutorSessionController
```

`OnDeviceAiEngine.prepare()` est lancé au démarrage dans le scope applicatif :
il copie le GGUF depuis les assets si nécessaire et charge le modèle. L'UI n'est
pas bloquée pendant cette préparation.

L'écran Tuteur ne parle plus à un faux moteur local. Il envoie le texte au
`TutorSessionController`, qui :

1. restaure la dernière session au démarrage ;
2. crée une session `ACTIVE` au premier message ;
3. reprend une session `PAUSED` avant le tour suivant ;
4. transmet un `StudentInput` à l'Orchestrateur ;
5. affiche le texte du tuteur, les sources citées et les avertissements de
   statut de source (les diagnostics pédagogiques restent internes) ;
6. relit le snapshot canonique après chaque tour.

Le snapshot ne conserve ni citations ni statut de validation. Les réponses
restaurées sont donc marquées « Réponse issue de ton historique : ouvre la
leçon pour vérifier sa source » et ne sont pas relues automatiquement au
démarrage ; seule une nouvelle réponse de la session déclenche la voix.

Le contenu pédagogique est lu depuis le module Education Core
`BI-G8-MAT-001` (`app/src/main/assets/education/modules/BI/G8/MAT/BI-G8-MAT-001`)
par `EducationCoreContentSource`. L'adaptateur de l'Orchestrateur utilise la
même instance de `DefaultEducationCore`, donc l'interface et le Tuteur voient
exactement le même contenu. `DemoMathContentSource` reste un repli local si le
module embarqué est absent ou invalide ; il n'est plus la source principale.
Le module mathématique est `DRAFT`/`RECONSTRUCTED`, avec validation technique
`PASS` et revues pédagogique et linguistique `PENDING`.

L'ancien moteur tuteur applicatif (`CurriculumTutorEngine`), son dépôt
(`CurriculumRepository`) et le seeding SQLite (`SeedLoader`) ont été supprimés.
L'écran Tuteur ne peut plus produire de réponse pédagogique en dehors de
l'Orchestrateur, et le contenu n'a plus qu'une seule source.

L'application utilise `OnDeviceAiEngine` par défaut. Le premier lancement copie
le GGUF dans `filesDir/models/` puis charge llama.cpp ; les lancements suivants
réutilisent le fichier si sa taille correspond. Si le modèle est absent, si le
chargement échoue ou si Qwen ne produit pas un brouillon validable, le pipeline
réessaie puis applique le fallback source déterministe.

Build et test sur Waydroid/émulateur :

```bash
./gradlew :app:assembleDebug --offline
$ANDROID_HOME/platform-tools/adb install -r \
  app/build/outputs/apk/debug/app-debug.apk
```

Aucun `adb reverse`, serveur Ollama ou trafic clair n'est requis. L'APK ne
déclare pas la permission `INTERNET`. Le détail du runtime est dans
`docs/ai/ON_DEVICE_QWEN.md`.

---

## 7. Couverture des tests

Tests d'intégration Phase 7 :

- `EducationCoreAdapterTest` : 5 tests avec le vrai `DefaultEducationCore`, dont
  la recherche du module mathématique `BI-G8-MAT-001` ;
- `DeterministicSourceAiEngineTest` dans `:ai:engine` : 3 tests de fidélité aux
  preuves et de déclaration du contrat ;
- `OllamaAiEngineTest` dans `:ai:engine` : 4 tests HTTP/schéma et 1 test réel
  Ollama/Qwen désactivé par défaut ;
- `TutorDraftSchemaTest` dans `:ai:engine` : 4 tests du schéma normatif, des
  budgets, des citations contraintes et de l'extraction des preuves ;
- `DefaultMwalimuOrchestratorTest` : 7 tests de conversation, cours, exercices,
  fallback, reprise et fin de leçon ;
- `DemoMathOrchestrationTest` dans `:app` : 4 tests du contenu de démonstration,
  de la façade réelle, de la correction et du contrôleur d'écran ;
- `EducationCoreContentSourceTest` dans `:app` : mapping réel de
  `BI-G8-MAT-001` et `BI-G6-FRA-001` vers les sections, exemples, questions et
  identifiants de choix des écrans ;
- `FrenchLessonOrchestrationTest` dans `:app` : recherche, plan de leçon,
  exercices et correction de la leçon `FRA-G6-001` avec le vrai Education Core ;
- `QuizAnswerEvaluatorTest` et `ProgressAggregationTest` dans `:app` : recours
  au correcteur déterministe, agrégation de progression et migration des
  anciens identifiants `math8-*` ;
- `SpeechAudioTest` dans `:voice:api` : 4 tests des contrats audio et des
  conversions ;
- `VoiceEngineInstrumentedTest` dans `:app` : 3 tests sur appareil (capture
  micro réelle, transcription ASR et synthèse TTS), hors Orchestrateur.

Vérifications exécutées :

```bash
./gradlew :voice:api:test :education:core:test :education:documents:test \
  :ai:engine:test orchestratorCheck :app:testDebugUnitTest \
  :app:assembleDebug --offline
./tools/validate.sh
```

Résultats :

- **143 tests Orchestrateur réussis, 0 échec** ;
- **12 tests AI Engine, 0 échec** (le test réel Ollama/Qwen est ignoré sans
  `MWALIMU_QWEN_TEST=1`) ;
- **4 tests `:voice:api` réussis, 0 échec** ;
- **13 tests applicatifs réussis, 0 échec** ;
- **19 tests Education Core réussis, 0 échec** ;
- **5 tests d'instrumentation vocale réussis sur Waydroid** : capture micro
  réelle, transcription ASR du WAV français, synthèse TTS Supertonic et
  lecture multi-phrases ;
- règle `checkOrchestratorDependencies` réussie ;
- APK debug `:app:assembleDebug` généré, environ **1,4 Go** avec les deux GGUF ;
- test manuel Waydroid x86_64 : copie + chargement en ~5 à 10 s, génération et
  validation de bout en bout, sans `INTERNET` ni `adb reverse`.

---

## 8. Limites et éléments non branchés

- Qwen 0.5B est embarqué, mais reste un modèle de démonstration : aucune revue
  pédagogique ou linguistique réelle, et des maladresses sont possibles.
- Aucun test arm64 ni téléphone 4 Go à ce jour ; les mesures viennent de
  Waydroid x86_64 (environ 640 Mo de PSS, 23 à 53 s par tour selon la charge).
- L'APK debug pèse environ 1,4 Go et duplique les GGUF ainsi que les modèles
  vocaux dans le stockage privé au premier lancement. Les ABI sont filtrées à
  `arm64-v8a` et `x86_64` ; les splits ABI ne sont pas encore configurés.
- L'annulation native du chat llama.cpp n'est pas disponible ; seule la collecte
  du résultat est annulée.
- Le STT et le TTS réels sont branchés au niveau applicatif (`:voice:android`),
  pas dans l'Orchestrateur : celui-ci reçoit seulement le texte transcrit avec
  `InputType.VOICE_TRANSCRIPT`. La voix est française uniquement. Un détecteur
  de fin de parole local et conservateur arrête l'enregistrement après un
  silence, mais aucun texte partiel n'est affiché et aucune mesure n'a été
  faite sur téléphone arm64.
- L'Education Core de kirundi n'a pas de contenu `VALIDATED`/`PUBLISHED`.
- Le module mathématique `BI-G8-MAT-001` est maintenant dans Education Core,
  mais reste `DRAFT`/`RECONSTRUCTED` : validation technique `PASS`, revues
  pédagogique et linguistique `PENDING`, pas de conformité officielle vérifiée.
- Les cartes de chapitre et l'écran Progrès lisent la même progression SQLite ;
  la migration des anciens identifiants est couverte par un test unitaire, mais
  la migration réelle n'est pas encore instrumentée sur téléphone.
- Les tests SQLite/SharedPreferences ne sont pas instrumentés sur téléphone.
- Le test sur le Nokia C32 reste à faire.
- Aucune synchronisation Internet : l'application reste hors ligne par
  conception. `OllamaAiEngine` reste un adaptateur de test non câblé.

---

## 9. Prochaine étape proposée

Après validation de la Phase 7 :

1. mesurer le runtime embarqué, la mémoire, la batterie et le premier lancement
   sur le Nokia C32 4 Go, puis vérifier le build arm64-v8a ;
2. décider si l'APK doit utiliser des splits ABI ou un téléchargement de modèle
   séparé pour réduire les ~1,4 Go ;
3. mesurer et valider le STT/TTS français sur le téléphone cible, puis clarifier
   la licence du modèle ASR et les restrictions Open RAIL-M de Supertonic 3 ;
4. instrumenter SQLite et le profil sur un appareil physique ;
5. charger un contenu Education Core réellement validé via
   `LearningContentSource` ;
6. instrumenter la migration SQLite et la reprise de la leçon en cours sur un
   appareil physique ;
7. ouvrir la Phase 8, sans jamais laisser le LLM décider du parcours.
