# ADR 0001 — Le JSON est la source de vérité, SQLite est un cache

- Statut : accepté (Phase 1)
- Date : 2026-11-03

## Contexte

Le contenu pédagogique doit rester lisible, relisible, diffusable et validable hors ligne. L'application Android existante utilise déjà SQLite pour la progression et les données locales.

## Décision

Les fichiers JSON versionnés dans `app/src/main/assets/education/` sont l'autorité éditoriale. SQLite (`education.db`) stocke un index reconstruisible, la progression de l'élève, les rapports de validation et le journal des imports.

## Conséquences

- Un module peut être validé et inspecté sans Android.
- La base peut être supprimée et reconstruite, sauf `progress` et `sync_outbox`.
- Les migrations de base ne modifient jamais le contenu JSON.
- Toute modification de contenu passe par un import ou une édition de fichier, jamais par une écriture SQLite directe.
- Les performances de recherche sont obtenues par un index en mémoire (BM25), pas par une base de documents.
