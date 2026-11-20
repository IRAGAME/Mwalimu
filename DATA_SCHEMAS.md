# Schémas de données

Statut : JSON Schema Draft 2020-12, normatif pour la structure. Les validateurs
Kotlin et Python ajoutent les règles métier inter-fichiers.

## 1. Emplacement et conventions

```text
schemas/
  common.schema.json
  library.schema.json
  module.schema.json
  metadata.schema.json
  lesson.schema.json
  exercise.schema.json
  assessment.schema.json
  resource.schema.json
  resources-manifest.schema.json
  assessments-manifest.schema.json
  validation-report.schema.json
  package-manifest.schema.json
  document.schema.json
  extracted-document.schema.json
  ingestion-job.schema.json
  extraction-proposal.schema.json
  source-reference.schema.json
  source-references-manifest.schema.json
  validation-record.schema.json
  examples/valid/*.json
  examples/invalid/*.json
```

Conventions :

- `$schema` = `https://json-schema.org/draft/2020-12/schema` ;
- `$id` stable sous `https://mwalimu.bi/schemas/...` ;
- objets fermés avec `additionalProperties: false` ;
- champs obligatoires explicites ;
- dates ISO 8601 UTC (`dateTime`) ;
- versions sémantiques (`semver`) ;
- SHA-256 hexadécimal minuscule sur 64 caractères ;
- identifiants validés par expressions régulières ;
- tableaux obligatoires présents même vides dans les objets persistés.

## 2. Identifiants canoniques

| Type | Motif |
|---|---|
| Module | `^[A-Z]{2}-G[0-9]{1,2}-[A-Z]{3}-[0-9]{3}$` |
| Leçon | `^[A-Z]{3}-G[0-9]{1,2}-[0-9]{3}$` |
| Document | `^DOC-[A-Z0-9-]{3,96}$` |
| Travail | `^JOB-[A-Z0-9-]{3,96}$` |
| Proposition | `^PROP-[A-Z0-9-]{3,96}$` |
| Provenance | `^REF-[A-Z0-9-]{3,80}$` |
| Validation | `^VALR-[A-Z0-9-]{3,96}$` |

Les identifiants canoniques restent `BI`, `G1`, `KIR`. Les alias `GRADE_1` et
`KIRUNDI` ne remplacent pas ces valeurs dans les identifiants.

## 3. Schémas existants

### 3.1 `library.json`

`Library` contient `schema_version` et `modules`. Chaque entrée référence un
module par identifiant, chemin, version et statut.

### 3.2 `module.json`

`EducationModule` décrit :

- identité pays/classe/matière ;
- langues ;
- version et statut de cycle de vie ;
- type de source ;
- séquences et leçons ;
- chemins de métadonnées, ressources, évaluations, rapport de validation ;
- catalogue de provenance optionnel `source_references_manifest`.

### 3.3 `metadata.json`

Compétences, objectifs généraux, prérequis, validation multi-axes, compteurs.
Les axes restent indépendants.

### 3.4 `lesson.json`

Leçon, objectifs, prérequis, blocs de contenu, activités, exercices, évaluation,
remédiation. Les objets peuvent porter `source_reference_ids`.

### 3.5 `exercise.json`

Exercice déterministe, types de réponse, clé de réponse, feedback, statut.
Une fixture technique ne peut pas être `PUBLISHED`.

### 3.6 `assessment.json`

Évaluation de leçon ou de module. `passing_score` est un **pourcentage**
(`0..100`). Les points bruts restent dans `grading.max_score` et
`grading.pass_score`.

### 3.7 `resource.json`

Ressource pédagogique, état (`AVAILABLE`, `MISSING`, `PLACEHOLDER`,
`VALIDATED`, `PUBLISHED`, `ARCHIVED`), hash, droits, version. Une ressource
manquante n'est jamais remplacée silencieusement.

### 3.8 Manifests

- `resources-manifest.schema.json` ;
- `assessments-manifest.schema.json` ;
- `package-manifest.schema.json` (paquet `.mwmodule`, import planifié) ;
- `validation-report.schema.json`.

## 4. Schémas documentaires ajoutés

### 4.1 `document.schema.json`

Décrit `DocumentRecord` :

- identité et métadonnées ;
- format, langue, pays, niveau, classe, matière ;
- auteur, éditeur, institution ;
- droits `ContentRights` ;
- version courante et historique de versions ;
- statut `ACTIVE`/`ARCHIVED` ;
- statut de validation documentaire ;
- import, origine, archivage, notes, dates.

Règle : `ARCHIVED` exige `archived_at` non nul.

### 4.2 `extracted-document.schema.json`

Décrit le texte dérivé :

- document et version ;
- format et parser ;
- pagination nullable ;
- texte et blocs ;
- avertissements ;
- pages nécessitant OCR ;
- moteurs OCR.

Aucune page n'est inventée pour un format non paginé.

### 4.3 `ingestion-job.schema.json`

Décrit un travail :

- type, statut, dates ;
- étapes `VALIDATE`, `PARSE`, `OCR`, `EXTRACT`, `INDEX` ;
- erreurs, avertissements ;
- résumé ;
- politique de reprise.

`INDEX` est déclaré mais non exécuté dans l'implémentation actuelle.

### 4.4 `extraction-proposal.schema.json`

Décrit une proposition :

- document/version source ;
- statut `PENDING`/`APPROVED`/`REJECTED` ;
- méthode ;
- réviseur et date ;
- contexte ;
- nœuds ;
- provenance ;
- confiance ;
- avertissements.

Règle : une proposition `APPROVED` ou `REJECTED` exige un réviseur et une date.

### 4.5 `source-reference.schema.json`

Décrit une provenance :

- document/version ;
- localisation page/chapitre/section/paragraphe/tableau/figure ;
- extrait ;
- relation ;
- transformation ;
- statut ;
- réviseur/date ;
- confiance ;
- liens de contenu ;
- création.

Règles :

- `page_end >= page_start` ;
- `confidence` dans `[0,1]` ;
- `VERIFIED` exige réviseur et date ;
- `REJECTED` exige réviseur ;
- liens de contenu uniques.

### 4.6 `source-references-manifest.schema.json`

Catalogue de module :

- `schema_version` ;
- `module_id` ;
- `references`.

Toute référence citée par un contenu doit exister dans ce catalogue.

### 4.7 `validation-record.schema.json`

Enregistrement immuable :

- sujet et version ;
- dimensions indépendantes ;
- statut global ;
- réviseur/date ;
- commentaires ;
- remplacement ;
- revalidation ;
- création.

## 5. Relations entre schémas

```text
DocumentRecord
   └── DocumentVersionRecord
          └── ExtractedDocument
                 └── ExtractionProposal
                        └── ProposalNode
                               └── ReferenceId ─────┐
                                                     │
SourceReference <────────────────────────────────────┘
   ├── DocumentId / version
   ├── SourceContentLink[]
   └── SourceValidationStatus

Module
   └── source_references_manifest ──> SourceReferencesManifest
           └── SourceReference[] ──> contenu via source_reference_ids

ValidationRecord
   └── sujet : CONTENT_ITEM | DOCUMENT | SOURCE_REFERENCE |
              EXTRACTION_PROPOSAL | RESOURCE
```

## 6. Publication

Un contenu `PUBLISHED` doit respecter :

- schéma valide ;
- trois axes historiques `PASS` dans les métadonnées et le rapport ;
- toutes les `SourceReference` liées `VERIFIED` ;
- aucune fixture technique publiée ;
- aucune ressource disponible sans hash vérifié.

Le schéma seul ne suffit pas : `ContentValidator` applique ces règles
inter-fichiers.

## 7. Exemples

Exemples valides :

- `document.curriculum.json` ;
- `extracted-document.pdf.json` ;
- `ingestion-job.completed.json` ;
- `extraction-proposal.pending.json` ;
- `source-reference.pending.json` ;
- `validation-record.pending.json`.

Exemples invalides :

- `document.archived-without-date.json` ;
- `extraction-proposal.approved-without-review.json` ;
- `source-reference.verified-without-reviewer.json` ;
- alerte de chemin de paquet, exercice sans clé, fixture technique publiée.

## 8. Validation

```bash
./tools/validate.sh
# ou
tools/.venv/bin/python tools/validate_content.py
tools/.venv/bin/python tools/validate_content.py --self-test
```

`tools/validate_content.py` charge les schémas, vérifie les exemples, applique
les règles métier et teste les cas négatifs. Le validateur Kotlin
`ContentValidator` complète les contrôles pour un module chargé.

## 9. Compatibilité

Les champs de provenance ajoutés aux modèles existants sont optionnels avec
valeur par défaut vide. Un ancien module sans `source_reference_ids` ni
`source_references_manifest` reste valide et chargeable. Voir
`MIGRATION_GUIDE.md`.

## 10. Limites

- Les schémas ne prouvent pas la vérité pédagogique ou linguistique.
- Aucun schéma ne signe cryptographiquement un document.
- Le schéma de paquet `.mwmodule` existe mais l'import n'est pas implémenté.
- La base SQLite et l'index BM25 n'ont pas de schéma implémenté dans cette
  extension.
