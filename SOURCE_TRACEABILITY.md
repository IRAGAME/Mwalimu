# Traçabilité des sources

Statut : modèle `SourceReference`, catalogue de module, liens de contenu,
service de provenance et contrôle de publication implémentés et testés.

## 1. Pourquoi

Chaque élément dérivé doit rester relié à la source exacte qui l'a inspiré ou
dont il a été extrait. La traçabilité permet :

- de vérifier une affirmation pédagogique ;
- de corriger une erreur à la source ;
- d'auditer une décision éditoriale ;
- de respecter les droits et l'attribution ;
- de bloquer la publication d'un contenu non vérifié.

## 2. Deux notions distinctes

### `SourceReference`

Objet de provenance de première classe :

- pointe un document versionné ;
- peut préciser page, chapitre, section, paragraphe, tableau, figure ;
- conserve un extrait source ;
- déclare la relation ;
- porte un statut de validation ;
- possède des liens vers le contenu dérivé.

### `Reference` bibliographique

Le modèle historique `Reference` reste une citation bibliographique. Il n'est
pas remplacé et ne doit pas être confondu avec `SourceReference`.

## 3. Identifiants

- `ReferenceId` : `REF-...`.
- `DocumentId` : `DOC-...`.
- Les identifiants sont immuables.
- Une nouvelle version de document ne change pas le `DocumentId` ; elle change
  `document_version`.

## 4. Structure

```json
{
  "reference_id": "REF-...-001",
  "document_id": "DOC-...",
  "document_version": "1.0.0",
  "page_start": 12,
  "page_end": 13,
  "chapter": "Chapitre 2",
  "section": "2.1",
  "paragraph": null,
  "table": null,
  "figure": null,
  "source_excerpt": "Texte exact...",
  "relationship": "DIRECT_EXTRACTION",
  "transformation": {
    "method": "RULE_BASED",
    "description": "Découpage par titres",
    "tool": "RuleBasedExtractor",
    "tool_version": "1.0"
  },
  "validation_status": "PENDING",
  "validated_by": null,
  "validated_at": null,
  "confidence": null,
  "notes": null,
  "content_links": [
    {
      "content_type": "EXTRACTION_PROPOSAL",
      "content_id": "PROP-...",
      "content_version": null
    }
  ],
  "created_at": "2026-11-03T00:00:00Z"
}
```

## 5. Relations

| Relation | Sens |
|---|---|
| `DIRECT_EXTRACTION` | Le contenu reprend directement le texte source |
| `CONTENT_REFERENCE` | Le contenu cite ou référence la source sans la copier intégralement |
| `ADAPTATION` | Le contenu reformule/adapte la source |
| `PEDAGOGICAL_INSPIRATION` | La source inspire une démarche, sans reprise textuelle |
| `CROSS_REFERENCE` | La source recoupe ou confirme une autre source |

La relation ne remplace pas l'extrait ni les pages. Elle décrit le degré de
transformation.

## 6. Transformations

`SourceTransformation` :

- `method` : `NONE`, `RULE_BASED`, `DOCUMENT_STRUCTURE`, `OCR`, `AI_ASSISTED`,
  `HUMAN_ASSISTED` ;
- `description` ;
- `tool` ;
- `tool_version`.

Une transformation assistée par IA doit être déclarée. Une extraction humaine
doit aussi être identifiable.

## 7. Statuts

| Statut | Effet |
|---|---|
| `PENDING` | Utilisable dans une proposition ; bloque toute publication dérivée |
| `VERIFIED` | Autorise la publication si les autres conditions sont remplies |
| `REJECTED` | Interdit l'usage dans une proposition et bloque la publication |

Règles :

- `VERIFIED` exige `validated_by` et `validated_at`.
- `REJECTED` exige `validated_by`.
- Un rejet doit être motivé dans le journal de validation.
- Une provenance rejetée ne peut pas être attachée à une proposition éditée.
- Une provenance ne change jamais de statut sans nouvel enregistrement de
  validation.
- Un document archivé ne peut pas être validé comme source active.

## 8. Liens de contenu

`SourceContentLink` contient :

- `content_type` : `LESSON`, `EXERCISE`, `ASSESSMENT`, `COMPETENCY`,
  `OBJECTIVE`, `PREREQUISITE`, `ACTIVITY`, `RESOURCE`,
  `EXTRACTION_PROPOSAL` ;
- `content_id` ;
- `content_version` optionnelle.

Les liens sont uniques par couple type + identifiant.

Pour une proposition, chaque provenance doit contenir un lien
`EXTRACTION_PROPOSAL` vers la proposition qui l'utilise. C'est vérifié à la
création et à la modification.

## 9. Catalogue de module

Un module peut déclarer :

```json
{
  "source_references_manifest": "source-references.json"
}
```

Le manifeste `SourceReferencesManifest` contient :

- `schema_version` ;
- `module_id` ;
- `references`.

Les contenus déclarent `source_reference_ids`. Le validateur vérifie :

- l'unicité des identifiants ;
- l'existence de chaque référence citée ;
- les plages de pages ;
- la confiance dans `[0,1]` ;
- les champs de réviseur ;
- les liens de leçons connues ;
- l'absence de provenance non vérifiée sur un contenu `PUBLISHED`.

Les anciens modules sans manifeste restent compatibles tant qu'ils ne
référencent aucune provenance.

## 10. Création et validation

Service : `ProvenanceService`.

`create(request)` :

- vérifie le document et la version ;
- vérifie les pages et la confiance ;
- refuse les liens dupliqués ;
- crée `PENDING` ;
- tronque l'extrait à 4 000 caractères ;
- sauvegarde la référence.

`validate(referenceId, verified, reviewer, comment)` :

- réviseur obligatoire ;
- rejet avec commentaire obligatoire ;
- vérifie les droits de traitement ;
- refuse la validation active d'un document archivé ;
- met à jour la référence ;
- crée un `ValidationRecord` de dimension `SOURCE_TRACEABILITY` ;
- relie la nouvelle revue à la précédente via `supersedes_record_id`.

## 11. Publication

`PublicationPolicy.mayPublish` et `ContentValidator` bloquent la publication si :

- les trois axes historiques ne sont pas `PASS` ;
- le rapport n'est pas cohérent ;
- une provenance d'un contenu `PUBLISHED` n'est pas `VERIFIED`.

Le code d'erreur stable est `SOURCE_REFERENCE_PUBLISH_GATE`.

## 12. Recherche et inspection

`DocumentSearch` indexe les références :

- identifiant ;
- chapitre, section, extrait, notes ;
- filtres de type de résultat.

La CLI expose :

- `documents-check` pour vérifier l'intégrité des provenances ;
- `document-inspect` pour lister les références d'un document.

## 13. Limites

- Aucun catalogue de provenance n'est fourni pour le contenu pilote actuel.
- Aucune validation humaine réelle n'est incluse.
- Aucun texte source kirundi réel n'est présent.
- La promotion d'une proposition vers une leçon n'est pas automatisée.
- Une provenance `VERIFIED` prouve une revue humaine, pas une vérité absolue.
