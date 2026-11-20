> Mise à jour : voir `../DATA_SCHEMAS.md` pour les schémas documentaires,
> la provenance, les propositions et le workflow de validation ajoutés.

# Schémas JSON — MWALIMU Education Core

Version : 1.0 — Phase 2  
Norme : JSON Schema Draft 2020-12  
Espace de noms : `https://mwalimu.bi/schemas/`

## 1. Inventaire

| Fichier | Objet validé | Références |
|---|---|---|
| `common.schema.json` | Définitions partagées : IDs, statuts, dates, langues, actions de tableau | — |
| `library.schema.json` | `library.json` | `common` |
| `module.schema.json` | `module.json` | `common` |
| `metadata.schema.json` | `metadata.json` | `common` |
| `lesson.schema.json` | `lessons/*.json` | `common`, `exercise` |
| `resource.schema.json` | Une ressource | `common` |
| `resources-manifest.schema.json` | `resources/resources.json` | `common`, `resource` |
| `exercise.schema.json` | Un exercice | `common` |
| `assessment.schema.json` | Une évaluation de module | `common` |
| `assessments-manifest.schema.json` | `assessments/assessments.json` | `common`, `assessment` |
| `validation-report.schema.json` | `validation/validation-report.json` | `common` |
| `package-manifest.schema.json` | `manifest.json` d'un `.mwmodule` | `common` |

Les fichiers d'instance ne contiennent **pas** de `$schema` : le schéma applicable est déterminé par le nom du fichier et le validateur.

## 2. Conventions

1. `additionalProperties: false` partout : un champ inconnu est une erreur, pas un avertissement.
2. Les objets obligatoires sont listés dans `required`. Un champ facultatif absent vaut `null` sémantique, pas « valeur par défaut inventée ».
3. Les dates sont des chaînes RFC 3339 en UTC (`2026-11-03T00:00:00Z`).
4. Les versions sont SemVer (`1.0.0`), les versions de schéma sont `MAJOR.MINOR` (`1.0`).
5. Les chemins sont relatifs au dossier du module, en `/`, sans `..`, sans chemin absolu, sans antislash.
6. Les identifiants sont en majuscules, séparés par des tirets. Voir `docs/DATA_MODEL.md`.
7. Une référence est toujours un identifiant, jamais un chemin de fichier.
8. Un tableau vide est autorisé uniquement lorsqu'il est explicitement prévu (`resource_ids`, `matching_pairs` en attente, etc.).
9. Les textes en français sont des consignes ou des métadonnées ; le contenu cible est en kirundi (`rn`) et reste vide tant qu'il n'est pas validé.
10. Aucune donnée d'élève, aucun secret, aucun chemin local ne doit apparaître dans un module.

## 3. Pipeline de validation

```mermaid
flowchart TD
    A[JSON brut] --> B{JSON valide ?}
    B -- non --> X[Refus explicite]
    B -- oui --> C{Schéma 2020-12 ?}
    C -- non --> X
    C -- oui --> D{Règles inter-fichiers ?}
    D -- non --> X
    D -- oui --> E{Fichiers et hash ?}
    E -- non --> X
    E -- oui --> F[Rapport technique PASS]
    F --> G{Revues pédagogique et linguistique}
    G -- PASS --> H[VALIDATED / PUBLISHED]
    G -- PENDING/FAIL --> I[DRAFT / REVIEW]
```

Le schéma JSON ne peut pas, à lui seul, vérifier l'existence d'un fichier, la cohérence entre deux documents ou une empreinte SHA-256. Ces contrôles sont réalisés par `tools/validate_content.py`.

## 4. Commandes

```bash
# Validation complète
python3 tools/validate_content.py

# Validation + mise à jour du rapport technique
python3 tools/validate_content.py --write-report

# Auto-test des schémas (cas valides et invalides)
python3 tools/validate_content.py --self-test

# Mode silencieux : n'affiche que les échecs et le résumé
python3 tools/validate_content.py --quiet
```

Le script utilise un environnement Python local :

```bash
python3 -m venv tools/.venv
tools/.venv/bin/pip install jsonschema
tools/.venv/bin/python tools/validate_content.py
```

Dépendances : `jsonschema` (avec `referencing`). Aucune connexion réseau n'est nécessaire après installation.

Codes de sortie :

| Code | Signification |
|---|---|
| `0` | Tous les contrôles techniques passent |
| `1` | Au moins un contrôle échoue |
| `2` | Erreur d'outillage (schéma absent, JSON illisible) |

## 5. Structure d'un module

```text
app/src/main/assets/education/
├── library.json
└── modules/
    ├── BI/G1/KIR/BI-G1-KIR-001/
    │   ├── module.json
    │   ├── metadata.json
    │   ├── lessons/
    │   │   ├── KIR-G1-001.json
    │   │   ├── KIR-G1-002.json
    │   │   ├── KIR-G1-003.json
    │   │   └── KIR-G1-004.json
    │   ├── resources/
    │   │   ├── resources.json
    │   │   ├── images/
    │   │   │   └── placeholder-demo.png
    │   │   └── audio/
    │   │       └── consigne-demo-fr.wav
    │   ├── assessments/
    │   │   └── assessments.json
    │   └── validation/
    │       └── validation-report.json
    └── BI/G8/MAT/BI-G8-MAT-001/
        ├── module.json
        ├── metadata.json
        ├── lessons/
        │   ├── MAT-G8-001.json
        │   ├── MAT-G8-002.json
        │   ├── MAT-G8-003.json
        │   └── MAT-G8-004.json
        ├── resources/
        │   ├── resources.json
        │   ├── MAT-G8-001.md
        │   ├── MAT-G8-002.md
        │   ├── MAT-G8-003.md
        │   └── MAT-G8-004.md
        ├── assessments/
        │   └── assessments.json
        └── validation/
            └── validation-report.json
```

Les leçons 005 à 010 ne possèdent pas de fichier : elles n'existent que comme entrées `PLANNED` dans `module.json`.

## 6. Exemples

### 6.1 Exercice déterministe valide

```json
{
  "exercise_id": "EX-KIR-G1-002-01",
  "type": "MULTIPLE_CHOICE",
  "prompt": "Que contient un tableau alphabétique ?",
  "instruction_language": "fr",
  "target_language": "rn",
  "resource_ids": ["RES-KIR-G1-002-IMG-01"],
  "choices": [
    { "choice_id": "A", "label": "Des lettres" },
    { "choice_id": "B", "label": "Des phrases complètes" },
    { "choice_id": "C", "label": "Des nombres" }
  ],
  "correct_choice_ids": ["A"],
  "answer_mode": "DETERMINISTIC",
  "grading": { "max_score": 1, "pass_score": 1 },
  "difficulty": 1,
  "competency_ids": ["COMP-KIR-G1-LECT-01"],
  "status": "DRAFT",
  "source_type": "RECONSTRUCTED"
}
```

### 6.2 Exercice invalide : clé de réponse absente

Fichier : `schemas/examples/invalid/exercise.missing-answer-key.json`

```json
{
  "type": "MULTIPLE_CHOICE",
  "answer_mode": "DETERMINISTIC",
  "correct_choice_ids": []
}
```

Le schéma exige `correct_choice_ids` non vide dès que `answer_mode = DETERMINISTIC` et que le type est un QCM.

### 6.3 Ressource manquante valide

Fichier : `schemas/examples/valid/resource.missing.json`

Une ressource `MISSING` est un objet valide : `sha256: null`, `size_bytes: 0`, `status: MISSING`. L'UI doit afficher l'absence, pas un substitut.

### 6.4 Paquet invalide : traversée de chemin

Fichier : `schemas/examples/invalid/package.path-traversal.json`

```json
{ "path": "../evil.sh" }
```

Le motif `relativePath` rejette `..`, les chemins absolus et les antislashs. L'import doit aussi refuser les liens symboliques et les entrées dupliquées.

### 6.5 Fixture technique publiée invalide

Fichier : `schemas/examples/invalid/exercise.technical-fixture-published.json`

Une `TECHNICAL_FIXTURE` ne peut être ni `PUBLISHED`, ni incluse dans une évaluation.

## 7. Auto-test

`--self-test` vérifie 13 cas :

- une leçon valide est acceptée ;
- un identifiant invalide est rejeté ;
- un chemin `../../etc/passwd` est rejeté ;
- un QCM déterministe sans clé est rejeté ;
- une fixture technique `PUBLISHED` est rejetée ;
- un manifeste avec `../evil.sh` est rejeté ;
- une ressource manquante valide est acceptée ;
- un exercice oral valide est accepté ;
- une empreinte de ressource modifiée est détectée ;
- une publication sans trois axes `PASS` est refusée ;
- une fixture technique dans une évaluation est détectée ;
- les fixtures de fichiers invalides sont bien rejetées.

## 8. Ajouter une leçon

1. Créer `lessons/<lesson_id>.json` à partir d'une leçon existante.
2. Changer `lesson_id`, `title`, `order`, `sequence_id` et les IDs internes (`OBJ-`, `BLK-`, `ACT-`, `EX-`).
3. Laisser le contenu linguistique kirundi vide tant qu'il n'est pas validé.
4. Ajouter la référence dans `module.json > lessons` avec `availability: "AVAILABLE"` et `path`.
5. Ajouter les exercices et l'évaluation formative dans la leçon.
6. Ajouter les ressources dans `resources/resources.json`, avec taille et SHA-256 si disponibles.
7. Mettre à jour `counts`.
8. Exécuter `python3 tools/validate_content.py --write-report`.

## 9. Ajouter une ressource

1. Déposer le fichier sous `resources/images/`, `resources/audio/` ou `resources/videos/`.
2. Calculer la taille et le SHA-256 :

```bash
sha256sum resources/audio/mon-fichier.wav
stat -c %s resources/audio/mon-fichier.wav
```

3. Créer l'entrée dans `resources/resources.json` avec `availability: "AVAILABLE"`, `status: "DRAFT"` (ou `PLACEHOLDER`), `source_type` correct.
4. Pour une image, renseigner `alt_text`.
5. Pour un audio, renseigner `duration_ms`, `sample_rate_hz`, `channels`.
6. Référencer l'ID dans la leçon ou l'activité.
7. Valider.

Une ressource en kirundi doit être `NATIVE_RECORDING` ou `OFFICIAL`. Une `TTS_DEMO` est obligatoirement en français.

## 10. Intégration continue

Sans dépôt Git, la commande de vérification est :

```bash
python3 tools/validate_content.py --self-test && python3 tools/validate_content.py
```

Elle peut être appelée avant chaque build Android :

```bash
python3 tools/validate_content.py && \
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ./gradlew :app:assembleDebug --offline
```

Le validateur ne dépend pas d'Android et peut tourner sur une machine de préparation hors ligne.

## 11. Limites connues

- Le schéma ne vérifie pas la qualité pédagogique ni la prononciation.
- Le schéma ne prouve pas qu'un texte est réellement du kirundi : seuls les blocs linguistiques vides et les règles de statut protègent les squelettes.
- L'auto-test ne remplace pas une revue humaine.
- Les formats audio/image sont vérifiés par extension et type MIME déclarés, pas par analyse binaire complète.
- La signature de paquet est prévue dans le schéma mais pas encore vérifiée par l'outil.
- La base SQLite et l'index BM25 seront implémentés en Phase 3/4.

## 12. État du module pilote

| Élément | État |
|---|---|
| Schémas | 12 fichiers, Draft 2020-12 |
| Leçons 001–004 | DRAFT, fichiers présents, sans contenu kirundi |
| Leçons 005–010 | PLANNED, DRAFT, sans fichier |
| Ressources | 8 manquantes, 2 démos techniques disponibles |
| Exercices | 9, dont 1 fixture technique |
| Évaluation sommative | PLANNED, sans exercice |
| Validation technique | PASS (57 contrôles, 0 avertissement) |
| Validation pédagogique | PENDING |
| Validation linguistique | PENDING |
