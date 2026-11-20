# Phase 3 — Rapport de livraison

Date : 2026-11-03  
Périmètre : mise en place de `:education:core`, `:education:android` et
`:education:cli`, avec modèles sérialisables, chargement strict, validation
métier et tests JVM.

## 1. Résultat

La Phase 3 est livrée. Les trois modules Gradle compilent et fonctionnent hors
ligne. Le noyau ne dépend ni d'Android, ni du réseau, ni d'un moteur IA, ni de
STT/TTS.

| Vérification | Résultat |
|---|---|
| Tests JVM `:education:core:test` | 13 tests, 0 échec |
| Validation métier Kotlin du module pilote | 249 PASS, 0 FAIL, 0 WARN |
| `tools/validate.sh --self-test` | 13/13 cas conformes |
| `tools/validate.sh --write-report` | PASS, 57 PASS, 0 FAIL, 0 WARN |
| Build Android hors ligne | `:education:android:assembleDebug`, `:app:assembleDebug` OK |
| Distribution CLI hors ligne | `:education:cli:installDist` OK |

Les axes pédagogique et linguistique restent `PENDING`. Aucune leçon n'a changé
de statut : 001 à 004 restent `DRAFT`, 005 à 010 restent `PLANNED`.

## 2. Modules et dépendances

```text
:app
  └── :education:android
        └── :education:core

:education:cli
  └── :education:core
```

- `:education:core` : Kotlin/JVM pur, `kotlinx.serialization` uniquement.
- `:education:android` : Android library, source d'assets et fabrique du noyau.
- `:education:cli` : application JVM de validation et d'inspection.
- `:app` : client Compose existant, désormais relié à `:education:android`.

Aucun module `education` ne dépend de l'orchestrateur, d'un LLM, de Qwen,
Ollama, llama.cpp, d'un service réseau ou d'Android dans le cas de `core`.

## 3. Contenu livré

### `:education:core`

- Value objects d'identifiants canoniques (`ModuleId`, `LessonId`, `ResourceId`,
  `ExerciseId`, etc.) avec validation à la construction.
- Modèles sérialisables : bibliothèque, module, métadonnées, leçons, activités,
  blocs, ressources, exercices, évaluations, rapport de validation, progression,
  manifeste de paquet.
- `EducationJson` : JSON strict, champs inconnus refusés, sans coercition.
- `ContentSource`, `FilesystemContentSource`, `PathSafety`.
- `EducationContentRepository` : chargement tout-ou-rien, erreurs explicites.
- `ContentValidator` : règles inter-fichiers, intégrité SHA-256, statuts,
  compteurs, références, fixtures techniques et garde linguistique des brouillons.
- API publique `EducationCore` et implémentation `DefaultEducationCore`.
- `ProgressStore` et `InMemoryProgressStore`.

### `:education:android`

- `AndroidAssetContentSource` : lecture des assets `education/`.
- `createEducationCore()` : câblage du noyau avec les assets et un
  `ProgressStore` optionnel.

### `:education:cli`

- `validate` : validation métier hors ligne et code de sortie non nul en cas
  d'échec.
- `inspect` : catalogue, leçons disponibles/planifiées et axes de validation.
- `--verbose` : affichage des contrôles `PASS`.

## 4. Tests

Trois suites JVM couvrent les contrats critiques :

| Suite | Cas |
|---|---|
| `IdentifierAndJsonTest` | 5 tests : identifiants, chemins, JSON strict |
| `PilotContentTest` | 4 tests : chargement du pilote, leçons, ressources, recherche |
| `ValidationRulesTest` | 4 tests : brouillon linguistique, hash, fixture, cohérence des axes |

Les tests utilisent les vrais assets de `app/src/main/assets/education` via la
propriété `education.contentDir`, afin de détecter une désynchronisation entre
le contenu et les validateurs.

## 5. Validation du contenu

```bash
tools/validate.sh --self-test
tools/validate.sh --write-report
./gradlew :education:core:test :education:cli:installDist --offline
education/cli/build/install/education-cli/bin/education-cli validate \
  --content-dir app/src/main/assets/education
```

La validation Python reste normative pour JSON Schema 2020-12. Le validateur
Kotlin ajoute les contrôles métier hors schéma. Les deux acceptent le module
pilote sans erreur.

## 6. Ce qui reste hors Phase 3

- Index inversé et BM25.
- Base SQLite `education.db`, migrations et persistance de progression.
- Import `.mwmodule` : staging, limites, sauvegarde, renommage atomique,
  vérification de signature.
- Adaptateur Android de stockage des modules importés.
- Intégration visuelle du cours dans l'UI Compose.
- Contenu kirundi réel, enregistrements natifs et validation humaine
  pédagogique/linguistique.

La Phase 4 peut maintenant se concentrer sur l'index, SQLite et l'import sans
modifier les schémas ni les modèles publics déjà livrés.
