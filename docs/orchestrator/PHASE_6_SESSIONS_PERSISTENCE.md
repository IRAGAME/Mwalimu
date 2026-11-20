# MWALIMU AI ORCHESTRATOR — Phase 6 : sessions et persistance

Statut : **Phase 6 validée. L'intégration applicative est décrite dans la Phase 7**.

Cette phase ajoute le cycle de vie des sessions, les mises à jour bornées du
snapshot, un codec JSON versionné et un mécanisme de migration. Aucun stockage
Android, SQLite ou Room n'est encore branché : l'adaptateur réel reste prévu en
Phase 7.

---

## 1. Composants ajoutés

| Composant | Emplacement | Rôle |
| --- | --- | --- |
| `SessionManager` | `orchestrator/core/.../session` | cycle de vie, reprise et sauvegarde |
| `DeterministicSessionManager` | `orchestrator/core/.../session` | implémentation sans Android ni IA |
| `SessionSnapshotCompactor` | `orchestrator/core/.../session` | bornes et stratégie de repli |
| `SessionSnapshotSizer` | `orchestrator/core/.../session` | mesure injectable de la taille persistée |
| `SessionLearningStateUpdater` | `orchestrator/core/.../session` | application d'une évaluation à l'état d'apprentissage |
| `SessionSnapshotDto` et DTO associés | `orchestrator/runtime/.../persistence` | format de stockage séparé du domaine |
| `SessionSnapshotMapper` | `orchestrator/runtime/.../persistence` | conversion domaine ↔ DTO |
| `JsonSessionSnapshotCodec` | `orchestrator/runtime/.../persistence` | encodage/décodage JSON et limite d'octets |
| `SessionSnapshotMigration` / `SessionSnapshotMigrator` | `orchestrator/runtime/.../persistence` | migrations versionnées |

Le noyau continue de dépendre uniquement de `SessionStorePort`. Le format JSON
et les DTO appartiennent au runtime et ne contaminent pas les modèles publics.

---

## 2. Cycle de vie d'une session

`DeterministicSessionManager` implémente directement `SessionApi` :

- `create` crée une session `ACTIVE`, avec un identifiant généré et la note
  fournie ou lue depuis le profil élève ;
- `getSession` recharge une session par son identifiant global ;
- `latestSession` renvoie la dernière session récupérable (`ACTIVE` ou
  `PAUSED`) ;
- `pause` passe une session active à `PAUSED` ;
- `resume` vérifie l'appartenance à l'élève, refuse une session terminée ou
  fermée, puis repasse la session à `ACTIVE` ;
- `close` persiste l'état `CLOSED` et rend l'opération idempotente.

Règles de sécurité et de cohérence :

- une session ne peut pas changer d'élève ni d'identifiant ;
- les changements de statut passent uniquement par `pause`, `resume` ou `close` ;
- la reprise d'une session appartenant à un autre élève renvoie
  `SESSION_NOT_FOUND`, sans révéler son existence ;
- une session fermée reste consultable mais ne peut plus être mise à jour ni
  reprise.

---

## 3. Mises à jour du snapshot

Le gestionnaire expose des opérations atomiques `charger → transformer →
sauvegarder` :

```kotlin
appendTurns(sessionId, turns)
applyLessonProgress(sessionId, progress)
applyLearningState(sessionId, state)
recordEvaluation(sessionId, evaluation, decision)
applyBoardActions(sessionId, actions)
update(sessionId) { snapshot -> snapshot.copy(...) }
```

`update` refuse toute modification du statut, de l'identifiant de session ou de
l'élève. `save` reste disponible pour sauvegarder un snapshot complet construit
par le pipeline.

Les sauvegardes appliquent systématiquement :

- la version de schéma courante ;
- la date de mise à jour ;
- la compaction des tours, actions de tableau, erreurs, stratégies et maîtrise ;
- la limite d'octets si un `SessionSnapshotSizer` est fourni par le runtime.

`recordEvaluation` applique une évaluation déterministe et la décision
pédagogique à l'état d'apprentissage. `AnswerEvaluation.attemptNumber` devient
la tentative courante ; la stratégie, la dernière réponse et les erreurs
récentes sont persistées sans intervention du LLM. Une réponse ouverte marquée
`manual_review_required` conserve le nombre de tentatives et n'ajoute aucune
erreur : elle reste orientée vers une revue humaine, jamais vers un échec.

Après chaque écriture réussie, le snapshot est placé dans un cache mémoire borné
à huit sessions. Le store reste la source durable ; un redémarrage du processus
retrouve les données via `SessionStorePort.find` ou
`SessionStorePort.latestFor`.

---

## 4. Format persisté

Le DTO `SessionSnapshotDto` est annoté `@Serializable` et contient :

- identité, statut, langue et niveau ;
- module, leçon, activité et exercice courants ;
- progression de leçon ;
- état d'apprentissage : maîtrise, dernière évaluation, erreurs, tentatives,
  stratégies et prochaine action ;
- résumé et derniers tours de conversation ;
- dernières actions de tableau ;
- dates de création, de mise à jour et de dernière interaction.

Les dates sont stockées en ISO-8601. Les actions de tableau utilisent un DTO plat
`type + champs optionnels`, plus simple à faire évoluer qu'une hiérarchie
polymorphe. Le mapper vérifie les champs obligatoires de chaque variante.

Le codec :

- tolère les champs inconnus ;
- refuse explicitement un schéma plus récent que celui du logiciel ;
- retourne `PERSISTENCE_FAILED` pour un JSON invalide, une date invalide ou un
  DTO incomplet ;
- vérifie la taille encodée avant de rendre le document.

---

## 5. Versions et migrations

La version courante est `SessionSnapshot.CURRENT_SCHEMA_VERSION = 1`.

`SessionSnapshotMigrator` applique une chaîne de migrations contiguës
`N → N+1`. Une migration doit :

- être pure ;
- conserver la progression pédagogique ;
- fournir une valeur par défaut explicite pour tout nouveau champ ;
- être testée avec un aller-retour complet.

Une version future, une version inconnue ou une migration manquante produit une
erreur structurée ; aucun document incompris n'est chargé silencieusement. Le
mécanisme est déjà testé avec une migration synthétique `1 → 2`.

---

## 6. Limites et stratégie de secours

Valeurs par défaut dans `OrchestratorConfig` :

| Limite | Valeur |
| --- | --- |
| Taille maximale d'un snapshot | 256 Ko |
| Tours récents | 12 |
| Actions de tableau | 24 |
| Erreurs récentes | 20 |
| Stratégies utilisées | 20 |
| Entrées de maîtrise | 100 |
| Caractères par tour | 2 000 |
| Caractères du résumé | 2 000 |

Si le snapshot dépasse la limite d'octets, la compaction retire dans l'ordre :

1. les actions de tableau ;
2. la moitié des tours les plus anciens ;
3. le résumé de conversation ;
4. la moitié des erreurs récentes ;
5. la moitié des entrées de maîtrise ;
6. les stratégies utilisées.

La progression de leçon, l'identité, le statut et la dernière évaluation sont
conservés en priorité. Si ces données critiques dépassent encore la limite, la
sauvegarde échoue avec `PERSISTENCE_FAILED` plutôt que de produire un snapshot
tronqué et trompeur.

---

## 7. Reprise et indisponibilité de l'IA

Le gestionnaire de session ne dépend d'aucun port AI Engine. Une session peut
donc être :

- créée hors ligne ;
- mise en pause ;
- rechargée après redémarrage ;
- reprise et consultée alors que le moteur de génération est indisponible.

Le test de reprise recrée un nouveau gestionnaire avec le même store et vérifie
la progression, l'état d'apprentissage, les tours et les actions de tableau.
Aucun Android, modèle réel, STT ou TTS n'est utilisé.

---

## 8. Vérifications

```bash
./gradlew orchestratorCheck
./gradlew :app:assembleDebug
```

Résultats :

- **129 tests Orchestrateur réussis, 0 échec** ;
- `api` : 3 tests ;
- `core` : 113 tests ;
- `runtime` : 10 tests ;
- `testing` : 3 tests ;
- règle `checkOrchestratorDependencies` réussie ;
- build Android `assembleDebug` réussi ;
- `:app` n'est toujours pas branché sur l'Orchestrateur.

Tests Phase 6 ajoutés :

- `SessionManagerTest` : 17 tests ;
- `SessionSnapshotCompactorTest` : 4 tests ;
- `SessionLearningStateUpdaterTest` : 4 tests ;
- `JsonSessionSnapshotCodecTest` : 8 tests ;
- les tests de fumée existants continuent de vérifier le couplage des modules.

Les tests couvrent la création, la reprise après redémarrage simulé, les
transitions de statut, les erreurs de persistance, la compaction, la limite
d'octets, l'aller-retour JSON de toutes les actions de tableau, les champs
inconnus et les migrations.

---

## 9. Ce qui n'est pas encore fait

- Adaptateur Android de persistance SQLite/Room : Phase 7.
- Câblage du `JsonSessionSnapshotCodec` dans un store réel : Phase 7.
- Façade `MwalimuOrchestrator` complète : Phase 7.
- Adaptateurs Education Core et AI Engine : Phase 7.
- Branchement du mode Cours sur l'Orchestrateur : Phase 7.
- LLM, STT et TTS réels : volontairement absents.

---

## 10. Prochaine étape proposée

Après validation, démarrer la **Phase 7 — intégration** :

- adaptateur Education Core ;
- adaptateur AI Engine ;
- adaptateur Android de persistance, utilisant le DTO et le codec de cette
  phase ;
- assemblage de la façade `MwalimuOrchestrator` ;
- branchement du mode Cours ;
- tests d'intégration avec doubles, puis avec composants réels disponibles.

Critère de sortie : un tour pédagogique réel ou simulé fonctionne depuis
l'application, avec sauvegarde et reprise de session sur Android.
