# MWALIMU — prototype d'interface Android

MWALIMU est un tuteur scolaire hors ligne pensé pour les élèves burundais.
Ce dépôt contient le **prototype Android** en Jetpack Compose, relié à
l'Orchestrateur pédagogique déterministe pour l'onglet Tuteur. Deux modèles
sont **embarqués dans l'APK** : **Bonsai 2 2B Q2_0** est privilégié sur les
appareils 4 Go ou plus, et **Qwen 2.5 0.5B Instruct Q4_K_M** reste le secours
faible RAM. Ils sont exécutés localement par llama.cpp. Sur le banc ancré de
reformulation, Bonsai est le seul qui reste fidèle aux preuves et produit un
français utile ; Qwen est plus rapide mais trop souvent incomplet ou hors
sujet. La latence Bonsai sur téléphone arm64 4 Go reste à mesurer. La
reconnaissance et la synthèse vocales françaises sont également
**réelles et embarquées** via sherpa-onnx et Supertonic 3 : aucun service vocal
Android ni accès réseau n'est utilisé.

## État actuel

- **Mode Cours vocal** comme écran principal : un avatar, des sous-titres, une
  leçon qui se déroule étape par étape et des commandes de lecture.
- Interface **Cours / Tuteur / Biblio / Progrès** avec navigation par onglets.
- Écrans de chapitre et de quiz en superposition.
- Contenu de français chargé depuis le vrai Education Core. L'application est
  actuellement configurée sur `BI-G5-FRA-001` (« Les types de phrases », 1
  leçon, 8 questions). Les modules `BI-G6-FRA-001` (lac Tanganyika) et
  `BI-G8-MAT-001` restent embarqués et couverts par les tests. Le fichier
  `app/src/main/assets/curriculum/math_8e.json` reste la source de repli locale
  et la provenance du contenu mathématique reconstruit.
- Choix du cours depuis le mode Cours, avec reprise de la leçon à zéro.
- Leçon lue à voix haute par un moteur TTS français embarqué.
- Question orale : le micro enregistre réellement, le moteur ASR transcrit en
  local, puis l'avatar répond avec une explication de professeur lue à voix
  haute.
- Tuteur textuel branché sur l'Orchestrateur, avec citations de sources,
  sauvegarde SQLite des sessions et reprise après redémarrage. Les écrans Cours,
  Chapitre et les réponses du Tuteur affichent le statut de provenance ; une
  réponse issue d'un contenu `DRAFT`/`RECONSTRUCTED` porte une mention explicite
  et n'est jamais présentée comme validée par un enseignant. La génération
  utilise Bonsai 2 2B en priorité, avec Qwen 2.5 0.5B en secours ; si le modèle
  ou la validation échoue, le fallback source déterministe prend le relais.
- Dictée réelle dans le Tuteur, conservée comme entrée `VOICE_TRANSCRIPT` tant
  que l'élève ne modifie pas le texte reconnu.
- Quiz interactif : sélection, vérification par `DeterministicExerciseEvaluator`,
  correction expliquée et score final.
- Progrès, série d'apprentissage, maîtrise par chapitre et badges.
- Interface et voix 100 % utilisables hors connexion.

Le badge **VOIX LOCALE** indique un moteur réellement embarqué. Le badge
**100 % hors ligne** rappelle que l'application ne déclare pas la permission
`INTERNET`. Le contenu et la progression viennent désormais d'Education Core et
de SQLite ; la démonstration ne sert que de repli si le module embarqué est
invalide. Aucun service vocal Android n'est appelé.

## Education Core hors ligne

Le noyau éducatif est séparé de l'UI et du moteur IA :

```text
education/core       noyau Kotlin/JVM pur : modèles, validation, recherche
education/documents  documents, parsing, OCR optionnel, extraction, provenance
education/android    adaptateurs assets Android et dépôt documentaire
education/cli        validation et inspection hors ligne
```

Il ne dépend ni du réseau, ni d'un LLM, ni de STT/TTS. Le cours pilote
`BI-G1-KIR-001` reste en `DRAFT` : aucune leçon n'est présentée comme validée ou
publiée. Aucun contenu kirundi n'est inventé.

Le module `BI-G8-MAT-001` fournit quatre leçons de mathématiques 8e
(fractions, équations du premier degré, théorème de Pythagore, pourcentages),
20 exercices à correction déterministe et une évaluation sommative. Il a été
migré depuis le contenu de démonstration `math_8e.json` et reste
`DRAFT`/`RECONSTRUCTED` : validation technique `PASS`, revues pédagogique et
linguistique `PENDING`, conformité au programme officiel non vérifiée.

Le module français actuellement sélectionné par l'application est
`BI-G5-FRA-001` : une leçon de 5e année fondamentale sur les types de phrases,
avec huit questions à choix multiple. Le module `BI-G6-FRA-001` reste embarqué :
une leçon de 6e année fondamentale (degré terminal), « Le lac Tanganyika, un
trésor à protéger », avec un texte explicatif original, cinq questions à choix
multiple, une réponse courte, deux productions ouvertes, une fiche pédagogique
et une évaluation formative. Les deux modules restent `DRAFT`/`RECONSTRUCTED` : validation
technique `PASS`, revues pédagogique et linguistique `PENDING`. Les sources
pédagogiques sont documentées dans
`ressources/burundi/francais_6e/NOTES_SOURCES.md` et
`docs/orchestrator/PHASE_8_MVP_FRENCH_LESSON.md`.

```bash
./gradlew :education:core:test :education:documents:test --offline
./gradlew :education:cli:installDist --offline
education/cli/build/install/education-cli/bin/education-cli validate \
  --content-dir app/src/main/assets/education
education/cli/build/install/education-cli/bin/education-cli documents \
  --documents-dir documents
education/cli/build/install/education-cli/bin/education-cli documents-check \
  --documents-dir documents
```

Vérification des schémas et des règles :

```bash
./tools/validate.sh
tools/.venv/bin/python tools/validate_content.py --self-test
```

Documents :

- `ARCHITECTURE.md` — architecture à jour
- `ARCHITECTURE_AUDIT.md` — audit et état d'implémentation
- `DOCUMENT_MANAGEMENT.md`
- `DOCUMENT_PROCESSING_PIPELINE.md`
- `PEDAGOGICAL_EXTRACTION.md`
- `SOURCE_TRACEABILITY.md`
- `VALIDATION_WORKFLOW.md`
- `API_REFERENCE.md`
- `DATA_SCHEMAS.md`
- `MIGRATION_GUIDE.md`
- `docs/EDUCATION_CORE_API.md`
- `docs/PHASE_3_REPORT.md`
- `docs/DATA_MODEL.md`

## Orchestrateur AI

L'Orchestrateur et l'AI Engine sont développés séparément du prototype, dans
des modules Kotlin/JVM purs :

```text
orchestrator/api       contrats, modèles, ports
orchestrator/core      noyau pédagogique déterministe
orchestrator/runtime   câblage et implémentations de l'Orchestrateur
orchestrator/testing   fixtures et faux ports
ai/engine              contrats et adaptateur Ollama de développement
ai/android             moteur IA embarqué (Qwen/Bonsai) via llama.cpp
voice/api              contrats STT/TTS Kotlin/JVM purs
voice/android          moteur vocal Android : sherpa-onnx + Supertonic 3
```

Ils définissent les modèles de domaine, les ports Education Core / AI Engine /
session, l'API publique par tour, les erreurs structurées, les événements et le
tableau noir. Le noyau contient les composants déterministes d'entrée,
d'intention, de contexte, de retrieval, de prompt, de décision pédagogique, de
correction d'exercice, de validation de réponse, de flux de leçon et de tableau
noir, la passerelle AI avec timeout et annulation, ainsi que le gestionnaire de
session, la compaction et le codec JSON versionné des snapshots.

La Phase 7 branche `:app` sur la façade `MwalimuOrchestrator` : sessions SQLite,
profil élève dans `SharedPreferences`, journalisation Logcat et vrai adaptateur
Education Core. L'application instancie un seul `DefaultEducationCore` à partir
des assets, puis le partage entre `EducationCoreContentSource` (interface) et
`EducationCoreAdapter` (Orchestrateur). La source de démonstration
`DemoMathContentSource` ne sert plus que de repli local si le module embarqué
est indisponible. L'ancien moteur tuteur applicatif et le seeding SQLite du
contenu ont été supprimés : ils dupliquaient les responsabilités de
l'Orchestrateur et de l'Education Core.

Les assets Education Core contiennent le module historique mathématique
`BI-G8-MAT-001`, le module français prioritaire `BI-G5-FRA-001` et le module
`BI-G6-FRA-001`, tous `DRAFT`/`RECONSTRUCTED`. La source de contenu et le Tuteur
ciblent `BI-G5-FRA-001` ; les résultats de quiz et les sessions sont conservés
localement. Le
double source-backed `DeterministicSourceAiEngine` reste disponible dans
`:ai:engine`. L'application utilise `OnDeviceAiEngine` (`:ai:android`), qui
charge un GGUF local depuis les assets et appelle llama.cpp sans serveur hôte.
`OnDeviceModelSelector` choisit Bonsai 2 2B par défaut sur un appareil 4 Go ou
plus. Qwen 2.5 0.5B reste le secours faible RAM et le fallback si Bonsai ne se
charge pas. Les deux modèles restent accessibles au banc d'évaluation avec
`-e modelId`.
`OllamaAiEngine` reste un adaptateur de test/développement, mais n'est plus
câblé dans l'APK.
Le STT et
le TTS réels sont branchés au niveau applicatif
(`:voice:android`), en dehors de l'Orchestrateur : celui-ci reçoit uniquement le
texte transcrit, avec le type `VOICE_TRANSCRIPT`.

La Phase 8 ajoute la leçon de français 6e année, son contenu Education Core, son
branchement dans l'écran Cours, le Tuteur et le quiz. La Phase 9 ajoute la leçon
de grammaire 5e année « Les types de phrases » et bascule la maquette sur
`BI-G5-FRA-001`. Les fiches pédagogiques, les sources, les limites et les
grilles de revue sont décrites dans
`docs/orchestrator/PHASE_8_MVP_FRENCH_LESSON.md` et
`docs/orchestrator/PHASE_9_MVP_GRAMMAR_LESSON.md`.

Le contrat de sortie du LLM est formalisé dans
`docs/ai/AI_ENGINE_CONTRACT.md` : schéma `tutor-draft-v1`, citations
obligatoires, validation déterministe et fallback source. Le prompt injecte
désormais ce contrat, et les capacités du moteur déclarent le schéma supporté.

La suite compte **141 tests Orchestrateur**, **14 tests AI Engine** (dont un
test réel Ollama/Qwen désactivé par défaut), **10 tests `:ai:android`**,
**5 tests `:voice:api`**, **19 tests `:voice:android`**, **19 tests
applicatifs**, **21 tests Education Core** et **16 tests Education Documents**.
Cinq tests d'instrumentation vérifient en plus la capture micro, le STT, le
TTS et la lecture multi-phrases réels sur un appareil Android. Trois tests
d'instrumentation opt-in évaluent le modèle : questions ouvertes, reformulation
ancrée dans les preuves et parcours de bout en bout jusqu'au validateur.

```bash
./gradlew :voice:api:test :education:core:test :education:documents:test \
  :ai:engine:test :ai:android:test orchestratorCheck \
  :app:testDebugUnitTest :app:assembleDebug --offline
./tools/validate.sh
```

### Moteur IA embarqué (Qwen / Bonsai)

Le Tuteur ne dépend plus d'Ollama ni d'un `adb reverse`. L'APK contient :

- `OnDeviceAiEngine` (`ai/android`) derrière `AiEnginePort` ;
- `OnDeviceModelSelector`, qui choisit Bonsai par défaut sur un appareil non
  low-RAM avec au moins 3 Go de RAM totale. Qwen reste le secours faible RAM et
  le fallback si Bonsai ne se charge pas ;
- l'AAR précompilé `net.ladenthin:llama-android:6.0.0` (arm64-v8a et x86_64),
  vendorisé dans `ai/android/libs/repo` ;
- le GGUF Bonsai 2 2B Q2_0
  (`Ternary-Bonsai-2-2B-Q2_0.gguf`, SHA-256
  `c2893fa6f951daee8b7263d5f49b455e57989ef56417a22125b03566dc560650`) ;
- le GGUF Qwen 2.5 0.5B Instruct Q4_K_M dans
  `app/src/main/assets/models/qwen2.5-0.5b-instruct-q4_k_m.gguf` ;
- le schéma `tutor-draft-v1` pour la validation, et une sortie minimale
  `{"answer": "..."}` pour le petit modèle embarqué. `OnDeviceAiEngine` ajoute
  les citations à partir des preuves réellement injectées : le modèle ne peut
  pas inventer d'identifiant de citation.

Au démarrage, `OnDeviceAiEngine.prepare()` copie le GGUF choisi dans
`filesDir/models/` (vérification de taille et fichier `.part`), puis charge le
modèle. La copie n'est refaite que si la taille attendue change. Un seul modèle
est chargé à la fois. Aucun accès réseau n'est demandé : l'APK n'a pas la
permission `INTERNET`.

```bash
./gradlew :app:assembleDebug --offline
$ANDROID_HOME/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
```

L'APK debug pèse environ **1,4 Go** avec les deux GGUF et les modèles vocaux
(Qwen 491 400 032 B, Bonsai 546 689 504 B, ASR ~68 Mo, TTS ~139 Mo,
bibliothèques natives et runtime). Avec Qwen seul, compter environ **910 Mo** ;
avec Bonsai seul, environ **960 Mo**. Prévoir au moins **3 Go** libres sur
l'appareil pour l'APK, les bibliothèques extraites et les copies privées des
modèles. `minSdk` est passé à **28** (Android 9), exigence de l'AAR llama.cpp.

`OllamaAiEngine` reste dans `:ai:engine` comme adaptateur de test/développement,
mais il n'est plus construit dans `AppContainer`. Test réel explicite :

```bash
# Ollama doit être lancé et le modèle disponible sur l'hôte.
MWALIMU_QWEN_TEST=1 ./gradlew :ai:engine:test --offline
```

Sur le banc ancré de reformulation (vrai prompt, vrais extraits de
`BI-G6-FRA-001`, sortie minimale), Bonsai est le seul modèle qui reste fidèle
aux preuves et couvre correctement les quatre notions. Qwen est plus rapide
mais produit des réponses incomplètes, hors sujet ou mélangées à l'anglais.
Bonsai est donc choisi en priorité sur un appareil 4 Go ou plus ; Qwen reste le
secours faible RAM. Le `ResponseValidator` conserve le dernier mot et le
fallback source reste actif.

La latence Bonsai reste le point bloquant : sur Waydroid x86_64, après
optimisation de la sortie, les quatre réponses courtes ont pris 106,5 / 66,6 /
66,3 / 70,0 s, contre 18,9 / 8,7 / 5,2 / 8,0 s pour Qwen. La première mesure
inclut la copie et le chargement du GGUF. Aucune mesure n'a encore été faite sur
le téléphone arm64 4 Go cible ; Waydroid n'est pas représentatif. Bonsai ne doit
donc pas encore être présenté comme validé pour la production. Pour réinstaller
le modèle : `./tools/fetch_bonsai_model.sh`, puis reconstruire l'APK. Détails :
`docs/ai/ON_DEVICE_BONSAI.md`. Licences : `THIRD_PARTY_NOTICES.md`.

### Moteur vocal embarqué

Le mode Cours et la dictée du Tuteur utilisent un moteur vocal français
entièrement local. L'application ne dépend ni de `SpeechRecognizer`, ni de
`TextToSpeech`, ni d'un serveur :

- `:voice:api` définit les contrats `SpeechRecognizerEngine` et
  `SpeechSynthesizer` en Kotlin/JVM pur ;
- `:voice:android` implémente l'ASR et le TTS avec l'AAR vendorisé
  `sherpa-onnx-2.0.1.aar` ;
- l'ASR utilise le modèle streaming Kroko français (`zipformer2`, PCM 16 kHz),
  décodé en `modified_beam_search` ;
- la capture est nettoyée avant décodage (silences de début/fin, volume) et une
  confiance acoustique faible déclenche une demande de relecture non bloquante ;
- le TTS utilise Supertonic 3 int8 à 44 100 Hz (10 voix, voix F1 par défaut),
  sans phonémisation externe ; une normalisation française (`dix`/`six`/`huit`)
  est appliquée au texte TTS sans modifier l'affichage, et le silence de bord
  du vocodeur est rogné pour réduire les pauses entre blocs ;
- les modèles sont copiés dans `filesDir/voice/` avec sidecars SHA-256 et
  version de jeu de modèles ;
- `VoiceController` possède le microphone, le lecteur PCM et les moteurs ;
- l'Orchestrateur ne voit que le texte transcrit, avec le type
  `VOICE_TRANSCRIPT` et la source `android_voice`.

L'APK ne déclare que `RECORD_AUDIO` et n'a pas la permission `INTERNET`. Les
ABI embarquées sont `arm64-v8a` et `x86_64`. Les assets ONNX ne sont pas
compressés.

```bash
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest --offline
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r \
  -e class bi.mwalimu.app.VoiceEngineInstrumentedTest \
  bi.mwalimu.app.test/androidx.test.runner.AndroidJUnitRunner
```

Sur Waydroid x86_64 / API 33, la capture micro produit 15 000 à 18 000
échantillons à 16 000 Hz, le WAV français de test est transcrit correctement et
la voix Supertonic reste intelligible (test TTS→ASR et lecture multi-phrases
instrumentés). Avec 5 étapes, 2 threads et rognage des silences de bord, les
mesures à chaud observées sont de l'ordre de **2,1 à 2,6 s** pour des phrases
courtes et **4,0 à 6,2 s** pour des textes plus longs ; les mesures à froid
varient selon la charge. Les réponses longues sont découpées en phrases puis en
blocs plus courts si nécessaire, la suite étant pré-synthétisée pendant la
lecture. Aucune mesure de latence ou de mémoire n'a encore été faite sur le
téléphone arm64 4 Go.

Détails, limites et licences : `docs/voice/OFFLINE_VOICE.md`.

Documents de conception :

- `docs/orchestrator/PHASE_1_ARCHITECTURE.md`
- `docs/orchestrator/PHASE_2_CONTRACTS.md`
- `docs/orchestrator/PHASE_3_MODULES.md`
- `docs/orchestrator/PHASE_4_CORE_FEATURES.md`
- `docs/orchestrator/PHASE_5_PEDAGOGY.md`
- `docs/orchestrator/PHASE_6_SESSIONS_PERSISTENCE.md`
- `docs/orchestrator/PHASE_7_INTEGRATION.md`
- `docs/orchestrator/PHASE_8_MVP_FRENCH_LESSON.md`
- `docs/ai/AI_ENGINE_CONTRACT.md` — contrat de sortie `tutor-draft-v1`
- `docs/ai/ON_DEVICE_QWEN.md` — runtime IA embarqué, build et limites
- `docs/ai/ON_DEVICE_BONSAI.md` — Bonsai 2 2B, banc ancré et mesures
- `docs/voice/OFFLINE_VOICE.md` — STT/TTS locaux, modèles et licences
- `THIRD_PARTY_NOTICES.md` — licences du modèle et des composants vendorisés

## Lancer le projet

Prérequis : JDK 17, Android SDK 36 et un appareil/émulateur API 28 ou plus.
Aucun serveur Ollama n'est nécessaire pour l'application ; le premier lancement
prépare le modèle embarqué (voir « Moteur Qwen embarqué »).

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

L'APK debug est généré ici :

```text
app/build/outputs/apk/debug/app-debug.apk
```

Configuration actuelle :

| Élément | Version |
| --- | --- |
| Android Gradle Plugin | 9.2.1 |
| Kotlin | 2.2.10 |
| Gradle | 9.4.1 |
| minSdk | 28 |
| targetSdk / compileSdk | 36 |

## Parcours de test

1. **Cours** : la leçon démarre automatiquement avec l'avatar et les
   sous-titres. Utiliser Précédent, Pause, Suivant et Question.
2. **Changer de cours** : toucher l'icône livre pour choisir un autre chapitre.
3. **Question** : toucher le micro, autoriser `RECORD_AUDIO`, parler ;
   l'enregistrement s'arrête automatiquement après un silence, ou toucher
   « Arrêter » à tout moment. La transcription locale est envoyée à
   l'Orchestrateur et la réponse est lue à voix haute.
4. **Faire le quiz** : à la fin de la leçon, lancer le quiz puis vérifier une
   réponse et terminer le parcours.
5. **Tuteur** : poser une question écrite, utiliser une suggestion ou dicter
   une question avec le micro.
6. **Biblio** : rechercher, filtrer et ouvrir un chapitre en version écrite.
7. **Progrès** : consulter les statistiques et ouvrir les réglages.

## Structure de l'interface

- `MainActivity.kt` : point d'entrée ; l'application expose le contenu déjà
  chargé par `AppContainer`.
- `ui/MwalimuRoot.kt` : navigation principale et barre d'onglets.
- `ui/screens/LessonScreen.kt` : mode Cours vocal, avatar, sous-titres et
  contrôles de lecture.
- `ui/screens/` : écrans Tuteur, Biblio, Chapitre, Quiz et Progrès.
- `ui/components/MwalimuAvatar.kt` : avatar dessiné localement avec Compose
  Canvas.
- `ui/components/` : cartes, boutons, barres de progression et icônes dessinées
  en Canvas.
- `ui/theme/` : couleurs, typographie et formes.
- `content/LearningContentSource.kt` : frontière de la source de contenu.
- `content/EducationCoreContentSource.kt` : mapping du module Education Core
  réel vers le modèle d'affichage existant.
- `content/DemoContent.kt` : modèle d'affichage et parsing de la démonstration
  de repli.
- `content/DemoMathEducationCorePort.kt` : double de démonstration conservé
  pour les tests, non câblé dans l'application.

## Ce qui reste simulé ou non validé

- La voix est réelle, mais uniquement en français. Aucun modèle kirundi n'est
  embarqué et la qualité vocale n'a pas été évaluée par des enseignants.
- Un détecteur local de fin de parole arrête l'enregistrement après un silence
  ou une durée maximale, mais il n'y a pas encore de texte partiel pendant la
  phrase. Le seuil n'est pas calibré sur des voix d'enfants et l'arrêt manuel
  reste disponible.
- Le Tuteur utilise Bonsai 2 2B en priorité et Qwen 0.5B en secours. Les deux
  restent de petits modèles : la qualité linguistique et pédagogique n'est pas
  encore validée par des enseignants, et les performances sur le téléphone 4 Go
  restent à mesurer.
- Bonsai 2 2B a été chargé et évalué sur Waydroid x86_64. Il est fidèle aux
  preuves sur le banc ancré, mais reste lent (66 à 106 s par réponse courte).
  Il n'a pas été mesuré sur l'appareil arm64 4 Go cible ; la latence doit être
  validée avant de le présenter comme runtime de production.
- Le module mathématique `BI-G8-MAT-001` est `RECONSTRUCTED` et `DRAFT` : sa
  validation technique passe, mais les revues pédagogique et linguistique et la
  conformité au programme officiel restent à faire.
- Les réponses du tuteur passent par l'Orchestrateur, la validation
  déterministe et un fallback source ; le modèle ne décide ni du parcours ni de
  la correction.
- L'écran Progrès et les cartes de chapitre lisent les résultats de quiz
  enregistrés localement. Les anciens identifiants `math8-*` sont migrés vers
  `MAT-G8-*` au premier lancement de la version 4 de la base SQLite.
- Le bouton « Espace parent » est un aperçu, sans contrôle parental réel.
- La licence du modèle ASR Kroko doit être clarifiée avant toute distribution.
  Le TTS Supertonic 3 est distribué sous **Open RAIL-M** ; ses restrictions
  d'usage et l'attribution à Supertone Inc. doivent être respectées.

## Prochaines étapes

1. Valider le mode Cours et la voix avec des élèves, puis ajuster le rythme, la
   taille du texte et la place de l'avatar.
2. Mesurer Bonsai sur le téléphone 4 Go cible (Nokia C32) : latence, mémoire,
   batterie, throttling et qualité française. Si la latence reste supérieure à
   45 s, raccourcir encore la réponse, améliorer l'orchestration ou évaluer
   Qwen3.5-0.8B ; sinon Bonsai peut devenir le runtime validé.
3. Clarifier la licence du modèle ASR, ou remplacer Kroko par un modèle
   français explicitement compatible avec la distribution prévue.
4. Faire relire `BI-G8-MAT-001` par des enseignants, vérifier son alignement
   sur le programme officiel, puis le promouvoir après validation. Brancher
   ensuite l'interface Cours sur `startLesson`/`continueLesson` et ajouter
   l'index BM25 persistant.
5. Tester le dépôt documentaire avec de vrais programmes officiels et des
   réviseurs pédagogiques/linguistiques.
6. Instrumenter SQLite et le profil sur appareil, puis tester la mémoire et la
   durée du premier lancement sur un appareil physique.
