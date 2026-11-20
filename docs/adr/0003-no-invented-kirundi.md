# ADR 0003 — Aucun contenu kirundi inventé dans le module pilote

- Statut : accepté (Phase 2)
- Date : 2026-11-03

## Contexte

Le cours `BI-G1-KIR-001` doit être intégré sans disposer de leçons, de mots, de prononciations ou d'audios validés. Le risque est qu'un modèle génératif ou un développeur comble les manques avec du contenu plausible mais faux, présenté comme pédagogique.

## Décision

1. Les leçons 001 à 004 sont des squelettes `DRAFT` : objectifs, structure, activités, consignes en français et métadonnées.
2. Les blocs de contenu linguistique (`LETTER`, `SYLLABLE`, `WORD`, `SENTENCE`) restent vides.
3. Les leçons 005 à 010 sont `PLANNED` et n'ont aucun fichier.
4. Les images et audios en kirundi sont `MISSING` / `TO_PROVIDE` / `TO_RECORD`.
5. Seuls deux fichiers de démonstration sont fournis : une image placeholder étiquetée et une consigne audio en français (`TTS_DEMO`).
6. Une synthèse vocale ne peut jamais produire de ressource en kirundi.
7. Le validateur refuse un bloc linguistique renseigné dans une leçon `DRAFT` et signale toute action de tableau linguistique non étiquetée.
8. Une leçon ne peut être `VALIDATED` ou `PUBLISHED` qu'avec les trois axes `PASS`.

## Conséquences

- Le module est utilisable pour tester l'architecture, pas pour enseigner le kirundi.
- L'UI doit afficher clairement « contenu à valider » et « ressource indisponible ».
- L'ajout de contenu réel est un acte éditorial explicite, tracé dans `version_history`.
- Le moteur IA ne peut pas combler les manques : il n'a pas d'accès en écriture au contenu.
