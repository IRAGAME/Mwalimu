# Phase 8 — Leçon de français pour le MVP

**Statut :** livrée pour revue utilisateur, contenu `DRAFT` / `RECONSTRUCTED`.

> **Note de continuité :** cette phase documente la leçon de 6e année
> `BI-G6-FRA-001`. La maquette active cible désormais la leçon de grammaire de
> 5e année `BI-G5-FRA-001`, décrite dans
> `PHASE_9_MVP_GRAMMAR_LESSON.md`. Le module de 6e reste embarqué et couvert par
> les tests.

## 1. Objectif

Préparer une leçon de français présentable et notable pour une classe terminale
du primaire burundais. La leçon choisie est destinée à la **6e année
fondamentale**, qui correspond au degré terminal dans l'organisation retenue
pour le MVP.

- **Module :** `BI-G6-FRA-001`
- **Leçon :** `FRA-G6-001`
- **Titre :** « Le lac Tanganyika, un trésor à protéger »
- **Type de texte :** texte explicatif à visée informative et incitative
- **Durée :** 45 minutes
- **Langue :** français
- **Statut :** `DRAFT` / `RECONSTRUCTED`

La leçon n'est pas présentée comme officielle ni validée. Elle doit être relue
par un enseignant burundais avant de passer en `REVIEW` ou `VALIDATED`.

## 2. Sources pédagogiques consultées

1. **Guide APPRENDRE / MENRS Burundi 2022**, *Guide du formateur —
   Amélioration des pratiques de classe des enseignants de Français du 3e
   cycle*.
   - URL : <https://apprendre.auf.org/wp-content/uploads/2022/04/Guide-formateur.pdf>
   - Pages consultées : 44-46, 65-83, 150-155, 180-182.
   - Usage : démarche de compréhension écrite, place de l'anticipation, de la
     compréhension globale, de la compréhension détaillée, du repérage et de la
     production. Le guide cite des textes de 6e année, dont « Les effets des
     feux de brousse » et « L'Océan Indien ».
2. **IFADEM Burundi — Livret 2**, *Renforcer les compétences à l'écrit*.
   - URL : <https://www.ifadem.org/fr/ressources-par-pays/burundi>
   - Pages consultées : 21-24.
   - Usage : lecture-compréhension en quatre temps pour le 3e degré
     (motivation, compréhension globale, compréhension de détail, expression
     libre).
3. **IFADEM Burundi — Livret 4**, *Les séquences pédagogiques*.
   - Pages consultées : 21-35.
   - Usage : organisation d'une séquence de français au 3e degré.
4. **Programme du degré terminal, 5e et 6e années, Burundi**.
   - Référence institutionnelle citée par le guide APPRENDRE.
   - Document officiel non consulté directement : les tentatives d'accès à
     UNESDOC ont échoué. La conformité au programme n'est donc pas vérifiée.

Les documents sources sont conservés dans `ressources/burundi/francais_6e/` et
`ressources/ifadem_burundi/`. Ils ne sont **pas** embarqués dans l'APK et ne
sont pas redistribués.

## 3. Choix pédagogique

La leçon suit une démarche en six temps :

1. anticipation et motivation (5 min) ;
2. lecture du texte (8 min) ;
3. compréhension globale (7 min) ;
4. compréhension détaillée et langue (12 min) ;
5. production écrite et orale (8 min) ;
6. entraînement autonome (5 min).

Le texte est **original**. Il parle du lac Tanganyika, de ses richesses, de la
pollution, de la déforestation, de la surpêche et des solutions possibles. Il
permet de travailler :

- la compréhension globale ;
- le repérage d'informations explicites ;
- la distinction cause / conséquence ;
- les connecteurs `parce que`, `car`, `à cause de`, `c'est pourquoi`, `donc`,
  `par conséquent` ;
- la production d'un message court.

## 4. Fichiers de contenu

```text
app/src/main/assets/education/modules/BI/G6/FRA/BI-G6-FRA-001/
├── module.json
├── metadata.json
├── lessons/FRA-G6-001.json
├── resources/FRA-G6-001-fiche.md
├── resources/resources.json
├── assessments/assessments.json
└── validation/validation-report.json
```

La fiche `FRA-G6-001-fiche.md` est le document essentiel conservé dans
Education Core. Elle contient le texte, le déroulement, les réponses attendues,
le barème, la remédiation et les références. Le fichier JSON de leçon contient
les objectifs, les activités, les blocs de contenu, les huit exercices et
l'évaluation formative.

Le module est déclaré dans
`app/src/main/assets/education/library.json`.

## 5. Exercices

| ID | Type | Contenu | Correction |
| --- | --- | --- | --- |
| `EX-FRA-G6-001-Q1` | choix multiple | thème principal | déterministe |
| `EX-FRA-G6-001-Q2` | choix multiple | conséquence de la déforestation | déterministe |
| `EX-FRA-G6-001-Q3` | choix multiple | connecteur de conséquence | déterministe |
| `EX-FRA-G6-001-Q4` | choix multiple | solution proposée | déterministe |
| `EX-FRA-G6-001-Q5` | choix multiple | but de l'auteur | déterministe |
| `EX-FRA-G6-001-Q6` | réponse courte | nombre de pays | déterministe |
| `EX-FRA-G6-001-Q7` | production écrite | deux phrases avec un connecteur | revue humaine |
| `EX-FRA-G6-001-Q8` | production orale | explication en une minute | revue humaine |

Les questions 7 et 8 ne sont jamais notées comme fausses par la machine. Elles
sont associées à un barème et à une revue humaine.

## 6. Intégration dans l'application

- `EducationCoreContentSource` lit le module `BI-G6-FRA-001` et mappe la leçon
  vers l'écran Cours.
- `AppContainer` sélectionne le module français et la 6e année pour la source
  de contenu et pour `TutorSessionController`.
- `QuizScreen` utilise `QuizAnswerEvaluator`, qui s'appuie sur
  `DeterministicExerciseEvaluator` de l'Orchestrateur pour corriger les
  questions fermées. Le LLM ne corrige pas les réponses.
- `TutorScreen` propose des questions sur le lac Tanganyika et interroge
  l'Orchestrateur avec le module français.
- `LibraryScreen` affiche la leçon de français et son statut `DRAFT`.
- Le mode Cours reste utilisable en texte si la voix n'est pas disponible.

## 7. Vérifications

Validation du contenu :

```bash
tools/.venv/bin/python tools/validate_content.py
```

Résultat pour `BI-G6-FRA-001` : **PASS technique**, 0 erreur, 0 avertissement,
43 contrôles PASS. Les axes pédagogique et linguistique restent `PENDING`.

Tests ciblés :

```bash
./gradlew :education:core:test :app:testDebugUnitTest
```

- `PilotContentTest` : le module français est chargé, validé et recherchable
  hors ligne.
- `EducationCoreContentSourceTest` : la leçon française est mappée vers cinq
  sections et cinq questions à choix multiple.
- `FrenchLessonOrchestrationTest` : l'adaptateur Education Core expose le vrai
  plan de leçon, les exercices, la fiche et la correction déterministe ; le
  Tuteur répond avec des citations et corrige une réponse fermée.

## 8. Limites connues

- Le contenu est `DRAFT` : aucune relecture par un enseignant burundais n'a
  encore eu lieu.
- La conformité au programme officiel n'est pas vérifiée.
- Les droits de réutilisation du guide APPRENDRE et des PDF IFADEM ne sont pas
  clarifiés ; ils ne sont pas redistribués dans l'application.
- Aucun test sur téléphone physique Nokia C32 n'a été réalisé.
- Le quiz de l'écran Cours utilise les cinq questions à choix multiple. Les
  questions ouvertes sont disponibles dans le contenu et dans l'Orchestrateur,
  mais leur saisie n'est pas encore exposée dans l'écran Quiz.
- Les tests SQLite et SharedPreferences ne sont pas instrumentés sur appareil.
- Le LLM, le STT et le TTS réels restent dépendants des modèles embarqués et
  des performances de l'appareil.

## 9. Grille de revue proposée

Pour noter la leçon, vérifier :

- [ ] le niveau correspond bien à la 6e année fondamentale ;
- [ ] le texte est adapté à des élèves de 11-13 ans ;
- [ ] les faits sur le lac Tanganyika sont exacts ;
- [ ] les questions couvrent la compréhension globale et détaillée ;
- [ ] les connecteurs de cause et de conséquence sont correctement expliqués ;
- [ ] les réponses attendues sont justes ;
- [ ] le barème des productions ouvertes est clair ;
- [ ] le français est correct et naturel ;
- [ ] la durée de 45 minutes est réaliste ;
- [ ] les activités de remédiation sont utilisables en classe.

## 10. Prochaines étapes

1. Faire relire la fiche par un enseignant de français du degré terminal.
2. Corriger les faits, le vocabulaire et le barème selon les retours.
3. Passer le module en `REVIEW`, puis `VALIDATED` si la revue est complète.
4. Enregistrer une version audio humaine ou vérifier la prononciation TTS des
   noms `ndagala`, `mukeke` et `Tanganyika`.
5. Ajouter la saisie des réponses ouvertes dans l'interface et leur revue
   enseignant.
6. Tester l'APK sur le Nokia C32 et mesurer la latence.
