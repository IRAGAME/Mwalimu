# ADR 0004 — Paquet `.mwmodule`, import atomique et politique REJECT

- Statut : accepté (Phase 1, précisé Phase 2)
- Date : 2026-11-03

## Contexte

Les modules peuvent être ajoutés hors ligne (clé USB, transfert local). Un import doit être sûr : pas d'écrasement silencieux, pas de traversée de chemin, pas de fichier partiel, pas de contenu non vérifié.

## Décision

1. Format `.mwmodule` : archive ZIP avec `manifest.json` à la racine.
2. Chaque fichier est listé dans `manifest.json` avec `size_bytes` et `sha256`.
3. L'import est atomique : staging → validation → vérification des hash → renommage → backup.
4. Politique de conflit par défaut : `REJECT`. Un module existant n'est jamais remplacé sans action explicite.
5. Refus des chemins absolus, des `..`, des liens symboliques, des entrées dupliquées et des fichiers non listés.
6. Limites de taille : archive, nombre de fichiers, taille décompressée, taille par fichier.
7. Un rapport d'import est conservé ; un échec ne laisse aucun fichier actif.

## Conséquences

- L'import peut être interrompu sans corrompre la bibliothèque.
- Une mise à jour de module est une nouvelle version, pas une mutation en place.
- La signature est prévue dans le schéma mais reste optionnelle tant qu'aucune clé n'est déployée.
- Le noyau ne fait jamais confiance au chemin fourni par l'archive.
