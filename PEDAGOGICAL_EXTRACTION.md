# Extraction pédagogique

Statut : extraction rule-based et workspace de propositions implémentés et
testés. L'extraction IA reste un adaptateur optionnel, jamais une dépendance.

## 1. Garanties

- Une extraction ne publie rien.
- Une extraction ne modifie aucune leçon, aucun exercice, aucune évaluation.
- Le résultat est une `ExtractionProposal` `PENDING`, éditable.
- Chaque nœud porte au moins une provenance.
- Chaque provenance pointe le document, la version et, si disponibles, les
  pages/sections et l'extrait exact.
- L'approbation d'une proposition ne vaut pas validation pédagogique ni
  publication.
- La confiance n'est jamais inventée.

## 2. Entrées

`ExtractionRequest` :

- `DocumentRecord` source ;
- `documentVersion` ;
- `ExtractedDocument` de cette version ;
- `ProposalId` ;
- date de création.

Le texte extrait doit exister. Le pipeline peut le produire juste avant, ou
réutiliser un texte déjà persisté.

## 3. Interface

```kotlin
interface PedagogicalExtractor {
    val method: ExtractionMethod
    fun extract(request: ExtractionRequest): ExtractionDraft
}

interface AiExtractionAdapter : PedagogicalExtractor {
    fun isAvailable(): Boolean
}
```

`ExtractionMethod` : `RULE_BASED`, `DOCUMENT_STRUCTURE`, `AI_ASSISTED`,
`HUMAN_ASSISTED`.

Un adaptateur IA peut être branché à la construction de `DocumentCore` ou de
`ProcessingService`, mais il n'est jamais instancié ni contacté implicitement.
Si aucun adaptateur n'est fourni, `RuleBasedExtractor` est utilisé.

## 4. Extraction rule-based

`RuleBasedExtractor` :

1. parcourt les blocs dans l'ordre source ;
2. ouvre une racine `LESSON` si nécessaire ;
3. transforme :
   - `CHAPTER` → `CHAPTER` ;
   - `SECTION` → `SECTION` ;
   - `TITLE`/`HEADING` avec label reconnu → nœud spécialisé ;
   - `PARAGRAPH` avec label explicite → `OBJECTIVE`, `COMPETENCY`,
     `PREREQUISITE`, `ACTIVITY`, `EXERCISE`, `ASSESSMENT`, `EXAMPLE`,
     `RESOURCE` ;
   - tableau → `RESOURCE` ;
   - figure/image → `RESOURCE` ;
4. attache chaque nœud au parent courant ;
5. crée une `SourceReference` `PENDING` pour chaque nœud ;
6. copie les informations de page, section, extrait et confiance ;
7. ajoute des avertissements si le contexte manque ou si le texte est tronqué.

Labels reconnus (insensibles à la casse et aux accents) : objectif,
compétence, prérequis, activité, exercice, évaluation, exemple, ressource,
matériel, chapitre, leçon.

L'extracteur ne complète jamais une phrase manquante. Il ne déduit pas un
objectif pédagogique absent du texte. Il ne traduit pas.

### Confiance

- Une confiance OCR est propagée du bloc vers le nœud et la provenance.
- Une extraction purement rule-based laisse `confidence = null`.
- Une confiance hors `[0,1]` est refusée.
- Le seuil de faible confiance produit `LOW_OCR_CONFIDENCE`, sans supprimer le
  contenu.

### Avertissements

- `LOW_OCR_CONFIDENCE` ;
- `NO_STRUCTURED_TEXT` ;
- `CONTEXT_INCOMPLETE` ;
- `PROPOSAL_TEXT_TRUNCATED` ;
- avertissements du parser/OCR recopiés lorsqu'ils sont pertinents.

## 5. Proposition

`ExtractionProposal` :

- `proposal_id`, `document_id`, `document_version` ;
- `status` : `PENDING`, `APPROVED`, `REJECTED` ;
- `method` ;
- `created_at`, `updated_at` ;
- `reviewed_by`, `reviewed_at`, `review_notes` ;
- `context` (pays, niveau, classe, matière, langue) ;
- `nodes` ;
- `source_reference_ids` ;
- `confidence` optionnelle ;
- `warnings`.

`ProposalNode` :

- `node_id` immuable ;
- `kind` ;
- `title`, `text` optionnel ;
- `order` ≥ 1 ;
- `source_reference_ids` non vide en pratique ;
- `confidence` optionnelle ;
- `children`.

Types de nœuds : `CHAPTER`, `SECTION`, `LESSON`, `OBJECTIVE`, `COMPETENCY`,
`PREREQUISITE`, `ACTIVITY`, `EXAMPLE`, `EXERCISE`, `ASSESSMENT`, `RESOURCE`.

## 6. Workspace éditable

`ProposalWorkspace` offre :

- `saveDraft(...)` ;
- `update(proposal)` ;
- `approve(proposalId, reviewer, notes)` ;
- `reject(proposalId, reviewer, reason)` ;
- `proposal(...)`, `proposals()`, `proposalsFor(documentId)`.

Règles de modification :

- seule une proposition `PENDING` est modifiable ;
- le document et sa version sont immuables ;
- le statut ne peut pas être changé par une simple édition ;
- les identifiants de provenance doivent rester uniques ;
- tout nœud doit référencer une provenance présente dans la proposition ;
- une provenance rejetée ne peut pas être attachée à une proposition ;
- chaque provenance doit être liée à `EXTRACTION_PROPOSAL` avec l'identifiant de
  la proposition ;
- une édition efface la revue précédente et remet la proposition dans l'état
  éditorial non revu ;
- `created_at` est conservé.

Approbation :

- réviseur obligatoire ;
- uniquement depuis `PENDING` ;
- toutes les provenances référencées doivent exister ;
- l'approbation n'exige pas encore `VERIFIED` : elle ne publie rien ;
- un second appel est refusé.

Rejet :

- réviseur et motif obligatoires ;
- uniquement depuis `PENDING` ;
- le motif reste dans `review_notes` ;
- la proposition reste stockée et consultable.

## 7. Frontière de promotion

La promotion vers une leçon ou une ressource est **hors** de ce module. Elle
doit être une opération explicite d'un outil éditorial de confiance, avec :

1. proposition `APPROVED` ;
2. provenance `VERIFIED` ;
3. validation pédagogique et linguistique humaine ;
4. validation technique ;
5. respect des droits ;
6. nouvelle validation du contenu produit ;
7. passage par `DRAFT → REVIEW → VALIDATED → PUBLISHED`.

Aucune fonction `approveProposal` ne réalise cette promotion.

## 8. IA optionnelle

Un adaptateur IA :

- ne reçoit que le texte extrait et le contexte nécessaires ;
- n'écrit jamais dans le dépôt sauf via une proposition ;
- ne peut pas changer un statut ;
- ne peut pas valider une provenance ;
- ne peut pas publier ;
- doit être explicitement configuré et testé ;
- n'est pas requis pour compiler, tester ou exécuter l'application.

Le noyau `:education:documents` n'a aucune dépendance Gradle à un moteur IA.

## 9. Limites

- Le rule-based ne comprend pas le sens pédagogique.
- Il peut mal classer un paragraphe sans label.
- Les tableaux complexes et figures ne sont pas interprétés.
- Aucune extraction de compétences officielles n'est garantie.
- Aucun contenu kirundi réel n'est fourni.
- L'approbation éditoriale n'est pas une validation pédagogique.
- La promotion vers le curriculum reste manuelle et non incluse dans cette
  extension.
