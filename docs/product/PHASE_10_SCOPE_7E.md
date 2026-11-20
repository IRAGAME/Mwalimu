# Phase 10 — Cadre du MVP 7e année fondamentale

**Date :** 19 novembre 2026  
**Statut :** intégration en cours — leçons 24 d'entrepreneuriat et 47 de français intégrées ; mathématiques et troisième matière à venir  
**Remplace :** la cible primaire 5e/6e des phases précédentes

## 1. Décision de périmètre

- L'école primaire est abandonnée comme cible du produit.
- Le produit vise désormais le cycle **7e, 8e, 9e année fondamentale**.
- Le MVP porte uniquement sur **la 7e année**.
- La première leçon intégrée est **la leçon 24 d'entrepreneuriat : Les qualités d'un entrepreneur**.
- La deuxième leçon intégrée est **la leçon 47 de français : L'emploi de leur et leurs**,
  à partir du guide de l'enseignant de français 7e (pp. 58-59).
- La leçon de mathématiques sera intégrée **à la fin**, après les matières
  déjà disponibles ; elle est plus complexe à reconstruire.
- Une **troisième matière** sera fournie par le porteur produit après les
  intégrations en cours.
- Les modules existants `BI-G1-KIR-001`, `BI-G5-FRA-001`, `BI-G6-FRA-001`
  et `BI-G8-MAT-001` restent retirés de la publication et de l'APK. Le
  catalogue ne contient que `BI-G7-ENT-001` et `BI-G7-FRA-001`.
- Les niveaux 8e et 9e peuvent être annoncés comme « à venir », sans contenu
  publié.

## 2. Conséquences sur l'application

| Élément | Cible |
|---|---|
| Modules du catalogue | `BI-G7-ENT-001` et `BI-G7-FRA-001` |
| Niveau par défaut | `G7` / « 7e année fondamentale » |
| Leçons disponibles | 2 leçons : `ENT-G7-024` et `FRA-G7-047` |
| Modules primaires | retirés de `library.json` et des assets |
| Module G8 maths | retiré, comme tous les autres modules |
| Bibliothèque | deux matières visibles : entrepreneuriat et français |
| Chat du tuteur | réponses locales immédiates sur les deux leçons |
| Session du tuteur | session de référence `BI-G7-ENT-001`, compatible avec l'historique existant ; les réponses locales couvrent aussi le français |
| Paramètres | niveau 7e par défaut ; 8e/9e non sélectionnables sans contenu |

Points de code adaptés :

- `app/src/main/java/bi/mwalimu/app/MwalimuApp.kt` : chargement de tous les
  modules du catalogue, message d'accueil générique, source locale multi-matières.
- `app/src/main/java/bi/mwalimu/app/orchestrator/TutorSessionController.kt` :
  `GradeLevel("G7")` et module de session `BI-G7-ENT-001` ; le mode IA ouvert
  reste désactivé.
- `app/src/main/java/bi/mwalimu/app/data/model/Models.kt` : niveau par défaut.
- `app/src/main/java/bi/mwalimu/app/data/SettingsRepository.kt` : préférence
  de niveau.
- `app/src/main/java/bi/mwalimu/app/ui/screens/LibraryScreen.kt` : synthèse
  « 2 matières », recherche par matière et cartes de leçon.
- `app/src/main/java/bi/mwalimu/app/ui/components/Common.kt` : matière et
  durée affichées sur chaque carte.
- `app/src/main/java/bi/mwalimu/app/ui/screens/LessonScreen.kt` : sélecteur
  de cours avec la matière.
- `app/src/main/java/bi/mwalimu/app/ui/screens/TutorScreen.kt` : suggestion
  de question sur « leur » et « leurs ».
- `app/src/main/java/bi/mwalimu/app/content/EducationCoreContentSource.kt` :
  chargement ordonné de tous les modules de `library.json` et visuel
  `FRA-G7-047`.
- `app/src/main/java/bi/mwalimu/app/content/LessonAnswerer.kt` : réponses
  locales immédiates sur les dix qualités et sur la règle « leur / leurs ».
- `app/src/main/assets/education/library.json` : deux modules.
- Tests unitaires : couverture de la leçon 47, des QCM et des réponses locales
  de français en plus de l'entrepreneuriat.

## 3. Contenu de la leçon 24 — entrepreneuriat

- Titre : **Les qualités d'un entrepreneur**.
- Question de départ : « Quelles sont les qualités d'un entrepreneur ? »
- Définition de l'entrepreneur et de la qualité.
- Dix qualités : créativité, remise en question, vision, détermination,
  organisation, patience, confiance en soi, compréhension, responsabilité,
  leadership.
- Exemples : Ngerageze, transformation de fruits en jus, réparation de
  téléphones.
- Justification de l'importance des qualités.
- Répétition guidée et synthèse de l'enseignant.
- Conduite humanisée : salutations, encouragements, demandes de répétition,
  questions de compréhension et invitations à mettre en pause ou à poser une
  question.
- 8 QCM corrigés localement, score final et remédiation.
- Fiche pédagogique et provenance.
- Statut `DRAFT` / `RECONSTRUCTED` jusqu'à validation enseignante.

## 4. Contenu de la leçon 47 — français

- Titre : **L'emploi de leur et leurs**.
- Question de départ : « Quand écrit-on “leur” et quand écrit-on “leurs” ? »
- Deux emplois : adjectif possessif devant un nom, pronom personnel avec un
  verbe.
- Règle d'accord : « leur » devant un nom singulier, « leurs » devant un nom
  pluriel ; l'accord se fait avec le nom possédé, pas avec le possesseur.
- Pronom personnel : toujours sans « s », remplace « à eux » ou « à elles » ;
  devient « lui » au singulier.
- Prononciation : à l'oral, « leur » et « leurs » se prononcent de la même
  façon ; le tuteur précise toujours « leur, sans s » et « leurs, avec s »,
  car le s de « leurs » ne s'entend pas.
- Exemples adaptés des corrigés du guide : nid, maison, crayon, cahiers,
  cantiques, maladies, médecins, maître, maman.
- Répétition guidée, synthèse de l'enseignant et transition vers les questions.
- Conduite humanisée : salutations, encouragements, demandes de répétition,
  questions de compréhension et invitations à mettre en pause ou à poser une
  question.
- 8 QCM corrigés localement, score final et remédiation.
- Fiche pédagogique et provenance.
- Statut `DRAFT` / `RECONSTRUCTED` jusqu'à validation enseignante.

## 5. Sources et validation

- Entrepreneuriat : **guide pédagogique d'entrepreneuriat 7e, MENRS/BEPES
  2017**, thème 4, leçon 24, pages 88-89.
- Français : **guide de l'enseignant de français 7e, Tome 2**, leçon 47,
  pages 58-59.
- Les deux guides ont été consultés sous forme de copies PDF.
- Le **manuel de l'élève d'entrepreneuriat** (pages 78-86) n'a pas été consulté.
- Le **livret de l'élève de français** (texte-support de « J'observe et je
  réfléchis » et rubrique « Je retiens ») n'a pas été consulté ; le guide y
  renvoie sans reproduire les pages.
- Les droits de reproduction ne sont pas vérifiés.
- La conformité aux programmes officiels complets n'est pas vérifiée.
- Une relecture par un enseignant burundais reste obligatoire avant de
  passer les modules en `REVIEW`, puis `VALIDATED`.
- Les contenus restent hors publication et ne doivent pas être présentés comme
  validés.

## 6. Critères d'acceptation du MVP 7e

1. L'application ne publie que les modules 7e (`BI-G7-ENT-001` et
   `BI-G7-FRA-001`).
2. Les leçons 24 et 47 sont accessibles et terminables hors ligne.
3. Chaque leçon affiche sa matière, sa source et son statut de validation.
4. Les quiz sont corrigés localement et le score final s'affiche.
5. Le tuteur répond immédiatement aux questions couvertes par les deux leçons.
6. Les modules primaires et G8 ne sont plus visibles.
7. Les tests de validation et les tests applicatifs passent.
8. L'APK debug est reconstruit et installé pour recette manuelle.

## 7. En attente

- Leçon de mathématiques 7e à intégrer à la fin.
- Troisième matière à fournir par le porteur produit.
- Manuels de l'élève pour les récits, textes-supports, photos et exercices
  exacts.
- Droits de réutilisation.
- Validation pédagogique et linguistique des deux modules.
- Décision sur le débit vocal final (0,75×, 0,80× ou 0,85×).
