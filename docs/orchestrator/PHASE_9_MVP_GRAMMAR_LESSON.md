# Phase 9 — Leçon de grammaire pour le MVP

**Statut :** livrée pour revue utilisateur, contenu `DRAFT` / `RECONSTRUCTED`.

## 1. Objectif

Remplacer la leçon de lecture de 6e année par une leçon de **grammaire de
5e année fondamentale**, choisie pour son ancrage dans un manuel et dans une
séquence pédagogique déjà corrigée.

- **Module :** `BI-G5-FRA-001`
- **Leçon :** `FRA-G5-001`
- **Titre :** « Les types de phrases »
- **Type :** grammaire — phrase déclarative, interrogative, exclamative,
  impérative
- **Durée :** 45 minutes
- **Langue :** français
- **Statut :** `DRAFT` / `RECONSTRUCTED`

La leçon n'est pas présentée comme officielle ni validée. Elle doit être relue
par un enseignant burundais avant de passer en `REVIEW` ou `VALIDATED`.

## 2. Sources consultées

1. **IFADEM Burundi — Les séquences pédagogiques, Livret 4**.
   - Séquence « Un vol étrange », partie « Grammaire : les types de phrases »,
     pages 22-24.
   - Corrigé de l'exercice de ponctuation « Butoyi et sa mère », page 36.
   - Licence du livret : Creative Commons BY-NC-SA.
2. **Pour apprendre le français, 5e année, livre de l'élève**, Bujumbura, BER,
   page 15.
   - Texte d'ancrage « Un vol étrange ».
   - Le manuel complet n'a pas été consulté ; seul un court extrait est cité
     dans la fiche, avec attribution.
3. **Programme officiel de français de 5e année (Burundi)**.
   - Référence institutionnelle non consultée directement ; la conformité au
     programme n'est pas vérifiée.

Les PDF sources restent dans `ressources/ifadem_burundi/`. Ils ne sont pas
embarqués dans l'APK et ne sont pas redistribués.

## 3. Choix pédagogique

La leçon suit une démarche expositive en sept temps :

1. annonce des quatre types de phrases (3 min) ;
2. explication de la phrase déclarative (6 min) ;
3. explication de la phrase interrogative (6 min) ;
4. explication de la phrase exclamative (6 min) ;
5. explication de la phrase impérative (6 min) ;
6. tableau récapitulatif (5 min) ;
7. questions et correction (13 min).

L'enseignant donne d'abord la règle, explique chaque type avec des exemples,
puis interroge les élèves. Les questions ne viennent qu'à la fin.

Chaque type est présenté comme un petit échange, avec la même routine mais des
transitions variées :

1. question de départ : « Qu'est-ce qu'une phrase… ? » ;
2. définition ;
3. deux ou trois exemples ;
4. justification de chaque exemple ;
5. répétition guidée : l'élève répète, puis l'enseignant redit la définition ;
6. transition vers le type suivant.

La formule répétée « Écoute l'explication » a été supprimée. L'exercice
« Butoyi et sa mère » et la production écrite sont proposés en prolongement
après le quiz, si le temps le permet ou en devoir.

Le dialogue support est adapté de la séquence IFADEM :

- « Ciza, tu es bien habillé. » → déclarative ;
- « Où as-tu trouvé ces habits ? » → interrogative ;
- « Comme ils sont beaux ! » → exclamative ;
- « Approche que je les touche ! » → impérative.

La fiche conserve la règle simplifiée du guide : la phrase impérative se termine
par un point d'exclamation. Une note pour l'enseignant rappelle qu'un point
simple est aussi possible à l'écrit.

## 4. Fichiers de contenu

```text
app/src/main/assets/education/modules/BI/G5/FRA/BI-G5-FRA-001/
├── module.json
├── metadata.json
├── lessons/FRA-G5-001.json
├── resources/FRA-G5-001-fiche.md
├── resources/resources.json
├── assessments/assessments.json
└── validation/validation-report.json
```

Le module est déclaré dans
`app/src/main/assets/education/library.json`.

## 5. Exercices

| ID | Type | Contenu | Correction |
| --- | --- | --- | --- |
| `EX-FRA-G5-001-Q1` | choix multiple | type de « Ciza, tu es bien habillé. » | déterministe |
| `EX-FRA-G5-001-Q2` | choix multiple | type de « Où as-tu trouvé ces habits ? » | déterministe |
| `EX-FRA-G5-001-Q3` | choix multiple | type de « Comme ils sont beaux ! » | déterministe |
| `EX-FRA-G5-001-Q4` | choix multiple | type de « Approche que je les touche ! » | déterministe |
| `EX-FRA-G5-001-Q5` | choix multiple | ponctuation de la déclarative | déterministe |
| `EX-FRA-G5-001-Q6` | choix multiple | ponctuation de l'interrogative | déterministe |
| `EX-FRA-G5-001-Q7` | choix multiple | ponctuation de l'exclamative | déterministe |
| `EX-FRA-G5-001-Q8` | choix multiple | ponctuation de l'impérative | déterministe |

Les huit questions sont posées à la dernière étape et corrigées par
`DeterministicExerciseEvaluator`. La production écrite proposée en prolongement
est relue par l'enseignant et n'est pas notée automatiquement.

## 6. Intégration dans l'application

- `AppContainer` cible désormais `BI-G5-FRA-001` et la 5e année pour la source
  de contenu et pour `TutorSessionController`.
- `EducationCoreContentSource` mappe la leçon vers sept sections, quatre points
  clés, un exemple résolu et huit questions. L'ordre de la démarche expositive
  est conservé : annonce, explication des quatre types, synthèse, puis questions.
- `MwalimuApp` accueille l'élève avec un message sur les types de phrases.
- `TutorScreen` propose des questions de grammaire.
- `LibraryScreen`, `SettingsRepository` et `StudentProfile` utilisent la 5e
  année comme niveau par défaut.
- Le module `BI-G6-FRA-001` reste dans la bibliothèque, mais n'est plus le
  module principal de la maquette.
- Les questions de cours sont servies immédiatement par `LessonAnswerer` à
  partir des sections humanisées. Les questions hors sujet reçoivent une
  réponse de cadrage. Le GGUF n'est pas préchargé par défaut : la mesure de
  latence et la décision sont documentées dans
  `docs/ai/LOCAL_TUTOR_LATENCY.md`.

### Enchaînement naturel de la voix

Le script oral est découpé en **10 blocs** : accueil, six parties d'explication,
exemple résolu, questions, conclusion. Chaque partie est lue d'un seul tenant ;
les pauses ne tombent plus entre deux phrases d'une même explication. Les
questions sont désormais placées après l'exemple, au moment de passer au quiz.

Deux mécanismes évitent les silences de synthèse :

- `VoiceController.prepareSpeech()` charge le modèle Supertonic 3 au démarrage
  de l'application, au lieu d'attendre le premier mot de la leçon ;
- `VoiceController.speakSequence()` synthétise le bloc suivant pendant que le
  bloc courant est lu, puis appelle `onSegmentStarted` pour synchroniser les
  sous-titres avec le début réel de chaque audio.

La vitesse de synthèse est fixée à **0,95×** pour que les élèves de 5e aient le
temps de suivre les explications et les sous-titres. Les commandes Pause,
Précédent, Suivant et Question restent prioritaires : elles annulent la séquence
en cours et reprennent au bloc affiché.

## 7. Vérifications

Validation du contenu :

```bash
./tools/validate.sh
```

Résultat pour `BI-G5-FRA-001` : **PASS technique**, 0 erreur, 0 avertissement,
43 contrôles PASS. Les axes pédagogique et linguistique restent `PENDING`.

Tests ciblés :

```bash
./gradlew :education:core:test :app:testDebugUnitTest
```

- `PilotContentTest` charge et valide le module, puis vérifie sa recherche
  hors ligne.
- `EducationCoreContentSourceTest` vérifie le mapping des sept sections, des
  quatre points clés (conservés dans le contenu écrit et la fiche), de
  l'exemple et des huit questions. Il vérifie aussi que les quatre
  explications contiennent la question de départ et la répétition guidée, et
  que la formule « Écoute l'explication » a disparu.
- `FrenchGrammarOrchestrationTest` vérifie le plan de leçon, la fiche, la
  recherche, la correction déterministe et la réponse du Tuteur avec citations.

Build complet :

```bash
./gradlew :education:core:test :app:testDebugUnitTest :app:assembleDebug orchestratorCheck
```

## 8. Limites connues

- Le contenu est `DRAFT` : aucune relecture par un enseignant burundais n'a
  encore eu lieu.
- La conformité au programme officiel de 5e n'est pas vérifiée.
- Le manuel de 5e complet n'a pas été consulté ; le texte d'ancrage est cité
  d'après le livret IFADEM.
- Les droits de réutilisation du livret IFADEM et du manuel ne sont pas
  clarifiés. Le livret est en CC BY-NC-SA ; le texte du manuel reste protégé.
- Aucun test sur téléphone physique Nokia C32 n'a été réalisé.
- Le quiz de l'écran Cours expose les huit QCM ; l'exercice de ponctuation et la
  production écrite restent des activités de prolongement non saisies dans
  l'écran Quiz.
- Les tests SQLite et SharedPreferences ne sont pas instrumentés sur appareil.
- Le LLM, le STT et le TTS restent dépendants des modèles embarqués et des
  performances de l'appareil.

## 9. Grille de revue proposée

- [ ] le niveau correspond bien à la 5e année fondamentale ;
- [ ] le dialogue support est adapté à des élèves de 10-12 ans ;
- [ ] les quatre types de phrases sont correctement définis ;
- [ ] chaque type est expliqué avec des exemples avant les questions ;
- [ ] la ponctuation de chaque type est exacte ;
- [ ] la nuance sur la phrase impérative est claire pour l'enseignant ;
- [ ] les réponses des huit QCM sont justes ;
- [ ] l'exercice « Butoyi et sa mère » et son corrigé sont fidèles au guide ;
- [ ] la production écrite est réaliste en prolongement ;
- [ ] le français est correct et naturel ;
- [ ] les droits de citation du manuel sont vérifiés.

## 10. Prochaines étapes

1. Faire relire la fiche par un enseignant de français de 5e année.
2. Corriger les formulations, le vocabulaire et le barème selon les retours.
3. Passer le module en `REVIEW`, puis `VALIDATED` si la revue est complète.
4. Vérifier les droits de citation du manuel avant toute diffusion publique.
5. Tester l'APK sur le Nokia C32 et mesurer la latence.
6. Envisager la leçon d'orthographe « L'accord du pronom interrogatif
   “lequel” » comme deuxième leçon de 5e.
