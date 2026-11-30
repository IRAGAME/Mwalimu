# Modèle de données — MWALIMU Education Core

Version : 1.0 — Phase 2  
Périmètre : cours pilote `BI-G1-KIR-001` (Kirundi, 1re année fondamentale,
Burundi) et module mathématique `BI-G8-MAT-001` (8e année fondamentale,
`DRAFT`/`RECONSTRUCTED`)

> **Note de publication** : ce document décrit le modèle de données du noyau.
> Le catalogue applicatif du MVP 7e contient uniquement `BI-G7-ENT-001` et
> `BI-G7-FRA-001`. Les modules G1 et G8 cités ici sont conservés comme
> références historiques et fixtures de tests, pas comme contenu publié.

## 1. Principes

1. **Le JSON est la source de vérité du contenu.** SQLite est un index et un cache de progression, jamais l'autorité éditoriale.
2. **Les identifiants sont immuables.** Un identifiant n'est jamais réutilisé, même après archivage.
3. **Les statuts sont explicites.** Aucun document invalide ne doit être chargé silencieusement.
4. **Les trois axes de validation sont indépendants** : technique, pédagogique, linguistique.
5. **Aucun contenu kirundi n'est inventé.** Les leçons 001 à 004 sont des squelettes `DRAFT`; les leçons 005 à 010 sont `PLANNED` et n'ont pas de fichier.
6. **Une ressource manquante est signalée, jamais remplacée** par un contenu de substitution présenté comme validé.
7. **Le moteur IA est un client en lecture seule.** Il ne peut pas modifier le contenu, les statuts ou les validations.

## 2. Vue d'ensemble

```mermaid
erDiagram
    LIBRARY ||--o{ MODULE : indexe
    MODULE ||--|| METADATA : décrit
    MODULE ||--o{ SEQUENCE : organise
    MODULE ||--o{ LESSON : contient
    MODULE ||--o{ RESOURCE : catalogue
    MODULE ||--o{ ASSESSMENT : évalue
    MODULE ||--|| VALIDATION_REPORT : valide
    SEQUENCE ||--o{ LESSON : regroupe
    LESSON ||--o{ OBJECTIVE : poursuit
    LESSON ||--o{ CONTENT_BLOCK : présente
    LESSON ||--o{ ACTIVITY : déroule
    LESSON ||--o{ EXERCISE : entraîne
    LESSON ||--o| ASSESSMENT : "évaluation formative"
    ACTIVITY ||--o{ BOARD_ACTION : pilote
    ACTIVITY }o--o{ RESOURCE : utilise
    EXERCISE }o--o{ RESOURCE : utilise
    EXERCISE ||--o{ CHOICE : propose
    ASSESSMENT }o--o{ EXERCISE : agrège
    RESOURCE }o--o{ LESSON : sert
```

## 3. Identifiants

| Entité | Format | Exemple | Portée |
|---|---|---|---|
| Pays | `^[A-Z]{2}$` | `BI` | global |
| Niveau | `^G[0-9]{1,2}$` | `G1` | global |
| Discipline | `^[A-Z]{3}$` | `KIR` | global |
| Module | `^[A-Z]{2}-G[0-9]{1,2}-[A-Z]{3}-[0-9]{3}$` | `BI-G1-KIR-001` | global |
| Séquence | `^[A-Z]{3}-G[0-9]{1,2}-S[0-9]{2}$` | `KIR-G1-S01` | module |
| Leçon | `^[A-Z]{3}-G[0-9]{1,2}-[0-9]{3}$` | `KIR-G1-001` | module |
| Objectif général | `^GOBJ-[A-Z0-9-]+$` | `GOBJ-KIR-G1-01` | module |
| Objectif de leçon | `^OBJ-[A-Z0-9-]+$` | `OBJ-KIR-G1-001-01` | leçon |
| Compétence | `^COMP-[A-Z0-9-]+$` | `COMP-KIR-G1-ORAL-01` | module |
| Prérequis | `^PRE-[A-Z0-9-]+$` | `PRE-KIR-G1-01` | module |
| Bloc de contenu | `^BLK-[A-Z0-9-]+$` | `BLK-KIR-G1-001-01` | leçon |
| Activité | `^ACT-[A-Z0-9-]+$` | `ACT-KIR-G1-001-01` | leçon |
| Ressource | `^RES-[A-Z0-9-]+$` | `RES-KIR-G1-001-IMG-01` | module |
| Exercice | `^EX-[A-Z0-9-]+$` | `EX-KIR-G1-001-01` | module |
| Évaluation | `^AS-[A-Z0-9-]+$` | `AS-KIR-G1-010-01` | module |
| Référence | `^REF-[A-Z0-9-]+$` | `REF-KIR-G1-CURR-01` | module |
| Choix | `^[A-Z0-9][A-Z0-9_-]{0,15}$` | `A`, `IMG_01` | exercice |

Règles :

- Un identifiant de leçon ne dépend pas de son ordre d'affichage. Réordonner une séquence ne change pas les IDs.
- Le suffixe `-F` désigne une évaluation formative locale (`AS-KIR-G1-001-F`).
- Les alias de compatibilité (`GRADE_1`, `KIRUNDI`) sont déclarés dans `module.json > aliases`; ils ne remplacent jamais les identifiants canoniques.
- Un chemin de fichier ne fait jamais partie de l'identité métier.

## 4. Statuts et validation

### 4.1 Cycle de vie

```mermaid
stateDiagram-v2
    [*] --> DRAFT
    DRAFT --> REVIEW: revue demandée
    REVIEW --> DRAFT: corrections
    REVIEW --> VALIDATED: 3 axes PASS
    VALIDATED --> PUBLISHED: publication autorisée
    PUBLISHED --> ARCHIVED: retrait
    ARCHIVED --> [*]
```

| Statut | Signification | Contrainte |
|---|---|---|
| `DRAFT` | Squelette ou travail en cours | Peut contenir des manques explicites |
| `REVIEW` | En revue | Validation technique `PASS` |
| `VALIDATED` | Contenu validé | Les trois axes `PASS` |
| `PUBLISHED` | Diffusable | Les trois axes `PASS` + décision éditoriale |
| `ARCHIVED` | Retiré du catalogue actif | Aucune nouvelle progression |

### 4.2 Axes de validation

| Axe | Vérifie | Qui |
|---|---|---|
| `technical` | Schémas, IDs, références, hash, chemins | `tools/validate_content.py` |
| `pedagogical` | Progression, objectifs, activités, évaluation | Revue pédagogique |
| `linguistic` | Orthographe, vocabulaire, prononciation kirundi | Locuteur natif / linguiste |

États : `PASS`, `FAIL`, `PENDING`, `NOT_RUN`, `NOT_APPLICABLE`, `WARN` (avertissement non bloquant dans un rapport).

`PUBLISHED` exige `PASS` sur les trois axes, dans `metadata.json > validation` **et** dans `validation-report.json`. Cette double vérification est contrôlée par le validateur.

### 4.3 Règle du module pilote

- `KIR-G1-001` à `KIR-G1-004` : `DRAFT`, fichiers présents, aucun contenu linguistique kirundi.
- `KIR-G1-005` à `KIR-G1-010` : `PLANNED`, `DRAFT`, aucun fichier de leçon.
- Toute promotion prématurée est un échec de validation.

## 5. Entités

### 5.1 Bibliothèque (`library.json`)

Index racine chargé au démarrage.

| Champ | Type | Obligatoire | Rôle |
|---|---|---|---|
| `schema_version` | string | oui | Version du schéma |
| `library_version` | `YYYY.MM.DD` | oui | Version de l'index |
| `generated_at` | date-time | oui | Génération |
| `modules[]` | array | oui | Modules installés |
| `modules[].module_id` | moduleId | oui | Identifiant |
| `modules[].version` | semver | oui | Version |
| `modules[].status` | statut | oui | Statut du module |
| `modules[].path` | chemin relatif | oui | Dossier du module |
| `modules[].checksum` | sha256/null | oui | Empreinte du paquet, si connu |

Le noyau refuse un module absent du disque, un chemin hors de la racine, ou un `module_id` différent de l'entrée d'index.

### 5.2 Module (`module.json`)

Manifeste de catalogue. Il ne contient **pas** le contenu des leçons.

| Champ | Type | Rôle |
|---|---|---|
| `module_id`, `title`, `description` | string | Identité |
| `country`, `education_system`, `education_level` | string | Contexte |
| `grade`, `grade_label`, `subject`, `subject_label` | string | Niveau et discipline |
| `languages` | objet | Langue cible (`rn`), consignes (`fr`), métadonnées (`fr`) |
| `version`, `status`, `source_type` | string | Version et cycle de vie |
| `aliases` | objet | Alias de compatibilité |
| `curriculum` | objet | Référence officielle et état de vérification |
| `sequences[]` | array | Séquences et leçons associées |
| `lessons[]` | array | Références de leçons, disponibilité et chemin |
| `metadata_path` | string | `metadata.json` |
| `resources_manifest` | string | `resources/resources.json` |
| `assessments_manifest` | string | `assessments/assessments.json` |
| `validation_report_path` | string | `validation/validation-report.json` |
| `counts` | objet | Compteurs déclarés, vérifiés par le validateur (`assessments` ne compte que les évaluations de module, pas les formatives locales) |

`lessons[]` :

| Champ | Rôle |
|---|---|
| `lesson_id` | Identifiant |
| `title` | Titre affiché |
| `sequence_id` | Rattachement |
| `order` | Ordre global dans le module |
| `availability` | `AVAILABLE` ou `PLANNED` |
| `status` | Cycle de vie |
| `path` | `lessons/<id>.json` si disponible, `null` si planifiée |
| `estimated_duration_minutes` | Durée |

### 5.3 Métadonnées (`metadata.json`)

Contient les objectifs généraux, compétences, prérequis, public, approche pédagogique, sources, auteurs, licence, historique de versions et synthèse de validation.

Les sources non vérifiées restent `verified: false`. Une source officielle ne peut pas être déclarée vérifiée sans référence consultable.

### 5.4 Séquence

Regroupement ordonné de leçons. Une leçon appartient à **exactement une** séquence. L'ordre des `lesson_ids` doit suivre l'ordre global des leçons.

### 5.5 Leçon (`lessons/<lesson_id>.json`)

Unité chargeable à la demande.

| Groupe | Champs |
|---|---|
| Identité | `lesson_id`, `module_id`, `country`, `grade`, `subject`, `language`, `content_languages` |
| Catalogue | `title`, `description`, `sequence_id`, `order`, `version`, `status`, `source_type` |
| Pédagogie | `pedagogical_stage`, `estimated_duration_minutes`, `objectives`, `competency_ids`, `prerequisites`, `materials` |
| Contenu | `content[]`, `activities[]`, `resource_ids[]` |
| Évaluation | `exercises[]`, `assessment`, `remediation` |
| Traçabilité | `metadata` (auteur, dates, notes de validation) |

Étapes pédagogiques : `DISCOVERY`, `PRACTICE`, `CONSOLIDATION`, `ASSESSMENT`.

### 5.6 Bloc de contenu

| Champ | Rôle |
|---|---|
| `block_id` | Identifiant local |
| `type` | `TEACHER_NOTE`, `INSTRUCTION`, `TRANSITION`, `EXAMPLE`, `NOTE`, `RESOURCE_CAPTION`, `LETTER`, `SYLLABLE`, `WORD`, `SENTENCE` |
| `language` | Langue du texte (`fr` pour les consignes, `rn` pour le contenu cible) |
| `text` | Texte ou `null` |
| `resource_id` | Ressource associée ou `null` |
| `status` | Statut du bloc |

Garde-fou : dans une leçon `DRAFT`, un bloc `LETTER`, `SYLLABLE`, `WORD` ou `SENTENCE` ne peut pas avoir de `text` renseigné. Le contenu linguistique ne s'ajoute qu'avec une validation.

### 5.7 Activité et actions de tableau

Une activité décrit une étape de classe, sa durée, ses ressources, ses exercices et une suite d'actions déclaratives.

Actions autorisées :

| Action | Payload |
|---|---|
| `SHOW_TEXT` | `text`, `style` (`HEADING`, `BODY`, `NOTE`, `EMPHASIS`) |
| `SHOW_LETTER` | `letter`, `case` (`UPPER`, `LOWER`), `size` |
| `SHOW_SYLLABLE` | `syllable` |
| `SHOW_WORD` | `word` |
| `SHOW_IMAGE` | `resource_id` |
| `PLAY_AUDIO` | `resource_id`, `repeat` |
| `WRITE_TEXT` | `text`, `size` |
| `HIGHLIGHT` | `target_id`, `color` |
| `DRAW_LINE` | `x1`, `y1`, `x2`, `y2` (0..1) |
| `SHOW_CHOICES` | `choices[]` (2 à 6) |
| `SHOW_WRITING_STROKES` | `strokes[][]` de points 0..1 |
| `CLEAR_BOARD` | objet vide |

Aucune action n'exécute de code. Le tableau est un interpréteur fermé.

### 5.8 Ressource (`resources/resources.json`)

Catalogue centralisé : une ressource est décrite **une seule fois**, puis référencée par ID depuis les leçons, activités et exercices.

| Champ | Rôle |
|---|---|
| `resource_id`, `module_id`, `lesson_ids` | Identité et rattachement |
| `type` | `IMAGE`, `AUDIO`, `VIDEO`, `DOCUMENT`, `TEXT`, `ANIMATION` |
| `name`, `description`, `language` | Description |
| `relative_path`, `mime_type` | Fichier attendu |
| `size_bytes`, `sha256` | Intégrité (obligatoires si `AVAILABLE`) |
| `availability` | `AVAILABLE` ou `MISSING` |
| `status` | `MISSING`, `PLACEHOLDER`, `DRAFT`, `REVIEW`, `VALIDATED`, `PUBLISHED`, `ARCHIVED` |
| `source_type` | `OFFICIAL`, `NATIVE_RECORDING`, `TO_RECORD`, `TO_PROVIDE`, `TTS_DEMO`, `GENERATED_PLACEHOLDER`, `IMPORTED` |
| `alt_text` | Obligatoire pour une image |
| `duration_ms` | Obligatoire pour un audio disponible |
| `technical` | Dimensions / fréquence / canaux |
| `validation` | Axes linguistique et technique |

Règles :

- `AVAILABLE` ⇒ fichier présent, `size_bytes > 0`, `sha256` valide.
- `MISSING` ⇒ `sha256: null`, `size_bytes: 0`, `status: MISSING`, aucun fichier au chemin réservé.
- `TTS_DEMO` ⇒ langue `fr` obligatoire. Une synthèse vocale ne peut jamais simuler le kirundi.
- `alt_text` obligatoire pour toute image, y compris manquante.

### 5.9 Exercice

| Champ | Rôle |
|---|---|
| `exercise_id`, `type` | Identité et format |
| `prompt`, `instruction_language`, `target_language` | Consigne |
| `resource_ids` | Supports |
| `choices[]`, `correct_choice_ids[]` | QCM et sélections |
| `expected_text`, `grading.accepted_answers[]` | Réponse textuelle |
| `matching_pairs[]` | Appariement |
| `components[]`, `correct_sequence[]` | Assemblage de syllabes |
| `answer_mode` | `DETERMINISTIC`, `HUMAN_REVIEW`, `AI_ENGINE_ASSISTED`, `NOT_EVALUABLE` |
| `grading` | Score max, seuil, sensibilité à la casse, rubric |
| `difficulty` | 1 à 3 |
| `competency_ids` | Compétences visées |
| `feedback` | Retours |
| `status`, `source_type`, `validation_note` | Cycle de vie et traçabilité |

Règle d'or : si `answer_mode = DETERMINISTIC`, une réponse correcte doit être déclarée. Sinon le schéma rejette l'exercice :

- QCM / sélection d'image / identification audio ⇒ `correct_choice_ids` non vide ;
- saisie texte ⇒ `expected_text` ou `accepted_answers` ;
- appariement ⇒ `matching_pairs` non vide ;
- assemblage ⇒ `correct_sequence` non vide ;
- écriture manuscrite / oral ⇒ jamais `DETERMINISTIC`.

Une `TECHNICAL_FIXTURE` ne peut jamais être `PUBLISHED` et ne peut jamais entrer dans une évaluation.

### 5.10 Évaluation

- Évaluation **formative** : objet local à la leçon (`assessment`), type `FORMATIVE`, exercices de la leçon.
- Évaluation **sommative / diagnostique** : fichier `assessments/assessments.json`, type `SUMMATIVE` ou `DIAGNOSTIC`, plusieurs leçons possibles.
- Une évaluation `AVAILABLE` doit référencer au moins un exercice.
- Une évaluation `PLANNED` ne référence aucun exercice et déclare `planned_exercise_count`.

### 5.11 Rapport de validation

Fichier `validation/validation-report.json`, régénéré par l'outil pour l'axe technique. Les axes pédagogique et linguistique sont conservés tels quels lors d'une régénération.

Chaque axe contient `status` et `checks[]` (`code`, `status`, `message`, `path`).

### 5.12 Manifeste de paquet (`.mwmodule`)

Fichier `manifest.json` à la racine d'une archive ZIP :

- `package_format: "MWALIMU_MODULE"` ;
- `module_id`, `module_version`, `min_core_version` ;
- `files[]` avec `path`, `size_bytes`, `sha256` ;
- `signature` (objet ou `null`).

Contraintes : pas de chemin absolu, pas de `..`, pas de lien symbolique, archive refusée si un fichier n'est pas listé ou si une empreinte diverge.

## 6. Relations et cardinalités

| Relation | Cardinalité | Contrainte |
|---|---|---|
| Module → Séquence | 1..* | IDs uniques, ordre unique |
| Module → Leçon | 1..* | IDs uniques, ordre unique |
| Séquence → Leçon | 1..* | couverture exacte, une seule séquence par leçon |
| Module → Ressource | 0..* | IDs uniques |
| Leçon ↔ Ressource | 0..* | référence par ID |
| Leçon → Objectif | 1..* | IDs uniques dans le module |
| Leçon → Activité | 1..* | IDs uniques dans le module |
| Activité → Exercice | 0..* | l'exercice appartient à la leçon |
| Leçon → Exercice | 0..* | IDs uniques dans le module |
| Leçon → Évaluation formative | 0..1 | exercices de la leçon uniquement |
| Module → Évaluation | 0..* | IDs uniques |
| Module → Rapport | 1 | version alignée |

## 7. Règles de cohérence vérifiées

Le validateur `tools/validate_content.py` contrôle :

1. Schémas JSON 2020-12 pour tous les fichiers.
2. Unicité des IDs de leçons, séquences, objectifs, activités, blocs, ressources, exercices, évaluations.
3. Correspondance `library.json` ↔ `module.json` ↔ `metadata.json`.
4. Couverture exacte des leçons par les séquences.
5. Cohérence des champs dupliqués dans `module.json` : `sequence_id`, `order`, `title`.
6. Existence de toutes les références (compétences, ressources, exercices, leçons, évaluations).
7. Présence des fichiers de leçons disponibles ; absence de fichiers pour les leçons `PLANNED` ; aucun fichier orphelin.
8. Intégrité des ressources disponibles (taille + SHA-256) et absence de fichier pour les ressources `MISSING`.
9. Compteurs déclarés = compteurs réels.
10. Règles de statut : `REVIEW`/`VALIDATED`/`PUBLISHED` et axes de validation.
11. Interdiction des fixtures techniques dans les évaluations.
12. Absence de blocs linguistiques renseignés dans les leçons `DRAFT`.
13. Chemins relatifs sans `..`, sans chemin absolu, sans antislash.
14. Cohérence du rapport de validation (module, version, axes).

## 8. Gestion des ressources manquantes

| Situation | Comportement du noyau | Comportement UI |
|---|---|---|
| Ressource `MISSING` | La référence reste valide ; `availability = MISSING` | Affiche « Ressource indisponible » ; aucune substitution |
| Leçon `PLANNED` | `getLesson()` retourne `NOT_AVAILABLE` | Carte grisée « À venir », non cliquable |
| Audio kirundi manquant | Ne jamais utiliser la démo française | Affiche l'absence ; la démo fr est étiquetée « démo française » |
| Fichier disponible mais hash invalide | Import/chargement refusé | Erreur explicite, pas de contenu |
| Ressource absente du catalogue | Référence invalide | Validation échoue ; module non chargé |

Aucun fallback silencieux. Aucun contenu généré n'est injecté à la place d'une ressource manquante.

## 9. Versionnement

- `version` de module et de leçon : SemVer `MAJOR.MINOR.PATCH`.
- `schema_version` : `MAJOR.MINOR`, indépendant de la version éditoriale.
- `MAJOR` : rupture de structure ou d'identifiant.
- `MINOR` : ajout de contenu ou de champ compatible.
- `PATCH` : correction sans changement pédagogique.
- Les IDs ne changent jamais lors d'un versionnement.
- Un module publié est immuable ; toute correction crée une nouvelle version.
- L'historique est conservé dans `metadata.json > version_history`.

## 10. Stockage SQLite (cache/index)

| Table | Rôle | Source |
|---|---|---|
| `modules` | Catalogue | `module.json` |
| `lessons` | Index des leçons | `module.json` + fichiers |
| `resources` | Index des ressources | `resources.json` |
| `progress` | Progression locale | Écriture applicative |
| `validation_reports` | Dernier rapport | `validation-report.json` |
| `imports` | Journal des imports | Import |
| `index_meta` | Version et date de l'index | Reconstruction |
| `schema_migrations` | Version du schéma DB | Migration |
| `sync_outbox` | File de synchronisation future | Écriture applicative |

Règles :

- La base peut être supprimée et reconstruite depuis les JSON, sauf `progress` et `sync_outbox`.
- Une migration sauvegarde la base avant modification.
- Un import n'écrase jamais un module existant sans politique explicite (`REJECT` par défaut).
- Les hash permettent de détecter un contenu modifié hors import.

## 11. API publique (lecture)

```kotlin
interface EducationCore {
    fun library(): Library
    fun module(moduleId: ModuleId): Module?
    fun lesson(lessonId: LessonId): LessonResult
    fun resource(resourceId: ResourceId): ResourceResult
    fun exercise(exerciseId: ExerciseId): Exercise?
    fun search(query: String, filters: SearchFilters): List<SearchHit>
    fun progress(lessonId: LessonId): Progress?
    fun saveProgress(progress: Progress): Result<Unit>
    fun validationReport(moduleId: ModuleId): ValidationReport?
}
```

`LessonResult` distingue `AVAILABLE`, `PLANNED`, `MISSING`, `INVALID`. Le moteur IA ne reçoit que des objets en lecture seule et ne peut pas appeler `saveProgress` pour le compte de l'élève sans passer par l'API hôte.

## 12. Sécurité

- Validation des chemins avant toute lecture de fichier.
- Refus des archives contenant `..`, chemins absolus, liens symboliques, entrées dupliquées.
- Limites de taille : archive, nombre de fichiers, taille décompressée, taille d'un fichier.
- Vérification SHA-256 de chaque fichier avant activation.
- Import atomique : staging → vérification → renommage → backup.
- Aucun écrasement silencieux : politique `REJECT` par défaut.
- Sauvegarde avant migration de base.
- Aucune exécution de code ou de script issu d'un module.
- Les ressources sont servies par le noyau, jamais par un chemin fourni par l'IA.

## 13. Fichiers de référence

- Schémas : `schemas/*.schema.json`
- Exemples : `schemas/examples/valid/`, `schemas/examples/invalid/`
- Contenu pilote kirundi : `app/src/main/assets/education/modules/BI/G1/KIR/BI-G1-KIR-001/`
- Contenu mathématique : `app/src/main/assets/education/modules/BI/G8/MAT/BI-G8-MAT-001/`
- Validateur : `tools/validate_content.py`
- Documentation des schémas : `docs/JSON_SCHEMAS.md`
