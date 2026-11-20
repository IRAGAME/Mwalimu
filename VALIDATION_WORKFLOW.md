# Workflow de validation

Statut : registre de validation, dimensions indépendantes, politique de
publication et garde-fous de contenu implémentés. Les validations humaines
réelles restent à effectuer.

## 1. Objectifs

- Séparer les types de revue.
- Conserver un historique immuable.
- Empêcher la publication de contenu en attente ou rejeté.
- Exiger une provenance vérifiée pour tout contenu publié.
- Ne jamais promouvoir automatiquement un brouillon.

## 2. Cycle de vie du contenu

```text
DRAFT → REVIEW → VALIDATED → PUBLISHED → ARCHIVED
```

- `REVIEW` est le statut canonique. `UNDER_REVIEW` n'est qu'un alias conceptuel
  documenté ; il n'est pas une valeur de schéma.
- Une transition exige une action explicite.
- Un contenu rejeté reste dans l'historique.
- Une modification d'un contenu `VALIDATED` ou `PUBLISHED` exige une nouvelle
  revue.
- `ARCHIVED` conserve l'historique et ne réécrit pas les validations passées.

## 3. Dimensions indépendantes

`ValidationDimensionName` :

| Dimension | Objet |
|---|---|
| `TECHNICAL` | Schémas, intégrité, cohérence, références, build |
| `DOCUMENT_AUTHENTICITY` | Authenticité et version du document source |
| `OFFICIAL_SOURCE` | Caractère officiel/autorisé de la source |
| `PEDAGOGICAL` | Pertinence pédagogique, progression, exactitude |
| `LINGUISTIC` | Langue, orthographe, terminologie, niveau |
| `SOURCE_TRACEABILITY` | Provenance, pages, extraits, liens |
| `RESOURCE_QUALITY` | Qualité, accessibilité, intégrité des ressources |
| `RIGHTS` | Licence, copyright, traitement, redistribution, attribution |

Une dimension ne peut pas masquer une autre. Un `PASS` technique ne vaut pas
validation pédagogique. Un `PASS` pédagogique ne vaut pas validation des droits.

## 4. États d'une dimension

`ValidationState` : `PASS`, `FAIL`, `WARN`, `PENDING`, `NOT_RUN`,
`NOT_APPLICABLE`.

Agrégation d'un enregistrement :

| Condition | Statut global |
|---|---|
| au moins un `FAIL` | `REJECTED` |
| toutes les dimensions `PASS` ou `NOT_APPLICABLE` | `APPROVED` |
| sinon | `PENDING` |

`WARN`, `PENDING` et `NOT_RUN` empêchent donc l'approbation automatique.

## 5. Enregistrement immuable

`ValidationRecord` :

- `record_id` (`VALR-...`) ;
- `subject_type` ;
- `subject_id` ;
- `subject_version` optionnelle ;
- `dimensions` ;
- `overall_status` ;
- `reviewer_identity` ;
- `reviewed_at` ;
- `comments` ;
- `supersedes_record_id` ;
- `revalidation_required` ;
- `created_at`.

Types de sujet : `CONTENT_ITEM`, `DOCUMENT`, `SOURCE_REFERENCE`,
`EXTRACTION_PROPOSAL`, `RESOURCE`.

Un nouvel enregistrement ne modifie pas l'ancien. Il le remplace par
`supersedes_record_id`. Une révocation crée un nouvel enregistrement
`REVOKED` avec `revalidation_required = true`.

## 6. Service

`ValidationWorkflowService.review(request)` vérifie :

- `subject_id` non vide et syntaxiquement valide ;
- réviseur obligatoire ;
- au moins une dimension ;
- pas de dimension dupliquée ;
- enregistrement remplacé existant si déclaré.

Il calcule le statut global, horodate les dimensions renseignées (sauf
`PENDING`/`NOT_RUN`) et persiste l'enregistrement.

Lorsque le sujet est un `DOCUMENT` et que la version examinée est la version
courante, `DocumentCore.review` reporte le résultat global sur
`DocumentRecord.validation_status` : `APPROVED → VERIFIED`,
`REJECTED/REVOKED → REJECTED`, sinon `PENDING`. Une revue portant sur une
ancienne version ne modifie pas le document courant.

`revoke(recordId, reviewer, comment)` exige un réviseur et un commentaire.
`DocumentCore.revoke` reporte aussi le statut `REJECTED` sur le document courant
lorsque l'enregistrement révoqué concerne sa version courante.

## 7. Validation d'une provenance

`ProvenanceService.validate` crée un `ValidationRecord` de dimension
`SOURCE_TRACEABILITY` et met à jour la `SourceReference`.

Une provenance :

- `PENDING` ne peut pas être publiée ;
- `VERIFIED` exige un réviseur et une date ;
- `REJECTED` exige un réviseur ;
- ne peut pas être validée active si le document est archivé ;
- ne peut pas être validée si les droits de traitement sont refusés.

Le rejet d'une provenance doit être motivé.

## 8. Validation d'une proposition

L'approbation éditoriale (`ProposalStatus.APPROVED`) :

- exige un réviseur ;
- n'est possible que depuis `PENDING` ;
- vérifie que les provenances existent ;
- ne vérifie pas encore les dimensions pédagogiques/linguistiques ;
- ne publie rien.

Le rejet :

- exige un réviseur et un motif ;
- conserve la proposition et son historique ;
- ne supprime aucun nœud.

Une proposition approuvée reste une proposition, pas une leçon.

## 9. Politique de publication

`PublicationPolicy.mayPublish` exige :

1. `metadata.technical == PASS` ;
2. `metadata.pedagogical == PASS` ;
3. `metadata.linguistic == PASS` ;
4. `report.technical.status == PASS` ;
5. `report.pedagogical.status == PASS` ;
6. `report.linguistic.status == PASS` ;
7. toutes les provenances fournies `VERIFIED`.

Le validateur métier ajoute :

- cohérence des rapports et métadonnées ;
- blocage des fixtures techniques publiées ;
- `LESSON_PUBLISHED_GATE` ;
- `MODULE_PUBLISHED_GATE` ;
- `SOURCE_REFERENCE_PUBLISH_GATE`.

Aucun `PENDING` ou `REJECTED` ne peut être publié.

## 10. Validation d'un document source

Un document source peut recevoir un `ValidationRecord` de sujet `DOCUMENT` avec
les dimensions pertinentes. Cela atteste la revue du document, pas la vérité de
tout contenu qui en sera dérivé.

La validation d'un document ne remplace pas :

- la validation de chaque provenance ;
- la validation pédagogique de la leçon produite ;
- la validation linguistique ;
- la validation des droits de redistribution.

## 11. Historique et audit

Tous les enregistrements sont conservés sous :

```text
validation/<VALR-ID>.json
```

Les propositions conservent `reviewed_by`, `reviewed_at`, `review_notes`.
Les références conservent `validated_by`, `validated_at`, `notes`.

`documents-check` vérifie les champs obligatoires et les liens de travaux.

## 12. Limites

- Aucun réviseur pédagogique ou linguistique réel n'est fourni.
- Aucun contenu kirundi n'est déclaré validé.
- Aucune signature cryptographique de validation n'est implémentée.
- La révocation existe dans le modèle mais la propagation automatique de
  `revalidation_required` vers tout le contenu n'est pas automatisée.
- La promotion d'une proposition vers le curriculum reste une opération
  éditoriale externe.
- Le workflow n'autorise jamais une publication sur simple passage technique.
