# ADR 0002 — Schémas JSON normatifs, validateurs métier écrits à la main

- Statut : accepté (Phase 2)
- Date : 2026-11-03

## Contexte

Le noyau doit refuser un document invalide sans dépendre d'un serveur, d'un moteur IA ou d'une bibliothèque lourde. Les règles incluent des contraintes inter-fichiers que JSON Schema ne peut pas exprimer : existence d'un fichier, SHA-256, couverture des séquences, cohérence des compteurs.

## Décision

1. Les schémas JSON Schema Draft 2020-12 de `schemas/` sont normatifs et versionnés.
2. Le noyau Kotlin utilise `kotlinx.serialization` pour la désérialisation et des validateurs métier écrits à la main pour les règles de cohérence.
3. Aucun validateur JSON Schema n'est embarqué dans l'APK : le coût en taille et en complexité n'est pas justifié.
4. Le validateur Python `tools/validate_content.py` sert de référence exécutable en CI et pour la préparation de contenu.
5. Les schémas sont testés par auto-test (cas valides et invalides).

## Conséquences

- Le noyau reste petit et sans dépendance lourde.
- Les schémas et les validateurs Kotlin doivent rester synchronisés : la CI exécute les deux.
- Un document peut être syntaxiquement valide mais rejeté par les règles métier ; le message d'erreur doit être explicite et stable.
- L'ajout d'un champ exige une mise à jour du schéma, du modèle Kotlin, du validateur et des exemples.
