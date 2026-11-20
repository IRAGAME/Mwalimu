# MWALIMU — Contrat de l'AI Engine

Statut : **v1.0, contrat de sortie du LLM**  
Schéma normatif : [`ai/engine/contracts/tutor-draft-v1.schema.json`](../../ai/engine/contracts/tutor-draft-v1.schema.json)  
Implémentation Kotlin du contrat : `TutorDraftContract` dans  
`orchestrator/api/src/main/kotlin/bi/mwalimu/orchestrator/model/AiContract.kt`  
Runtime applicatif : **Bonsai 2 2B Q2_0 en priorité, Qwen2.5-0.5B-Instruct
Q4_K_M en secours**, embarqués dans l'APK via `OnDeviceAiEngine`
(`:ai:android`) et llama.cpp. Sur le banc ancré de reformulation, Bonsai reste
dans les preuves et produit un français nettement plus utile que Qwen 0.5B.
Qwen reste le secours faible RAM et le fallback de chargement. La latence
Bonsai sur téléphone arm64 4 Go reste à mesurer ; Waydroid x86_64 n'est pas
représentatif. `OllamaAiEngine` reste un adaptateur de test/développement, non
câblé dans `AppContainer`.

---

## 1. Rôle du moteur IA

L'AI Engine est un **générateur de langage sous contrat**. Il transforme un
prompt déjà borné en un brouillon de réponse. Il ne pilote ni le parcours, ni la
pédagogie, ni la progression, ni la correction des exercices.

L'Orchestrateur reste seul responsable de :

- choisir l'intention, la stratégie et les contraintes pédagogiques ;
- sélectionner les preuves envoyées au modèle ;
- décider quels exercices sont posés et comment ils sont corrigés ;
- parser et valider la sortie du modèle ;
- résoudre les citations vers des sources autorisées ;
- produire le `TutorTurn` final, les actions de tableau et les suggestions ;
- appliquer un fallback déterministe en cas d'échec.

Le moteur IA ne produit donc **jamais** un `TutorTurn`, un `ValidatedResponse`,
une note d'exercice ou une modification de progression.

### Non-objectifs

- Choisir une ressource absente des preuves.
- Inventer un identifiant de ressource ou de passage.
- Corriger un QCM ou un vrai/faux.
- Décider de révéler ou non la solution complète.
- Modifier le tableau noir directement.
- Écrire en base ou dans le profil élève.
- Utiliser le réseau lorsque le mode hors ligne est actif.

---

## 2. Interface du port

Le contrat indépendant du runtime est `AiEnginePort` :

```kotlin
interface AiEnginePort {
    suspend fun capabilities(): OrchestratorResult<AiCapabilities>
    suspend fun generate(request: GenerationRequest): OrchestratorResult<GenerationResponse>
    fun stream(request: GenerationRequest): Flow<GenerationStreamEvent>
    suspend fun cancel(requestId: RequestId)
}
```

Un moteur réel (llama.cpp embarqué, Ollama, autre runtime local ou moteur
simulé) doit respecter ce port sans exposer ses types internes à
l'Orchestrateur. Le moteur applicatif est `OnDeviceAiEngine` dans `:ai:android` ;
`OllamaAiEngine` reste disponible dans `:ai:engine` pour les tests HTTP, et le
double déterministe `DeterministicSourceAiEngine` pour le diagnostic.

### Capacités obligatoires

`capabilities()` doit notamment déclarer :

- les langues réellement supportées ;
- la fenêtre de contexte et la taille de sortie maximale ;
- `supportsJsonMode = true` pour le contrat `tutor-draft-v1` ;
- `supportedResponseSchemas` contenant `tutor-draft-v1` ;
- le support ou non du streaming.

Le champ Kotlin correspondant est :

```kotlin
AiCapabilities.supportedResponseSchemas: Set<String>
```

---

## 3. Contrat d'entrée

L'Orchestrateur fournit un `GenerationRequest` contenant :

| Champ | Rôle |
|---|---|
| `requestId` | Identifiant de traçabilité de la tentative. |
| `prompt.system` | Instructions système, stratégie et contrat de sortie. |
| `prompt.messages` | Contexte borné, preuves, historique récent et question. |
| `prompt.responseFormat` | `ResponseFormat.Json("tutor-draft-v1")`. |
| `prompt.templateId` / `templateVersion` | Version du prompt utilisé. |
| `prompt.estimatedInputTokens` | Estimation de budget. |
| `parameters` | Limites de génération, température et séquences d'arrêt. |
| `locale` | Langue attendue de la réponse. |

### Invariants du prompt

- Le prompt système interdit explicitement d'inventer une règle, un exemple ou
  une source.
- Les preuves sont fournies sous la forme :

  ```text
  [P1] resource=... passage=...
  Titre : ...
  Statut : ...
  Extrait : ...
  ```

- Les identifiants `resource` et `passage` sont les seules références
  autorisées pour les citations.
- Si aucune preuve n'est disponible, le prompt demande de le dire clairement au
  lieu d'inventer.
- Pour une stratégie `EXPLAIN`, le prompt demande de s'appuyer sur tous les
  éléments pertinents de la preuve, et pas seulement sur le premier exemple ou
  la première cause. Cela réduit les réponses partielles quand la leçon
  énumère plusieurs causes.
- Le contrat JSON complet est injecté dans le prompt système par
  `TutorDraftContract.promptInstruction`.

Le moteur ne doit pas ajouter de connaissances externes au contenu du prompt.

---

## 4. Contrat de sortie `tutor-draft-v1`

La sortie est **un seul objet JSON**, sans texte autour et sans bloc Markdown.
Le parseur tolère les clôtures Markdown, le texte parasite et les champs
inconnus pour la robustesse, mais ce n'est pas une permission : le modèle doit
produire le JSON seul, avec les seuls champs du schéma.

### 4.1 Champs

| Champ | Type | Obligatoire | Contraintes |
|---|---|---|---|
| `answer` | string | oui | Non vide, 1 500 caractères maximum. |
| `steps` | array[string] | non | 8 étapes maximum ; les étapes vides sont ignorées. |
| `citations` | array[Citation] | non | Chaque citation doit résoudre une preuve fournie. |
| `followUpQuestion` | string \| null | non | Chaîne non vide si présente. |
| `confidence` | `LOW` \| `MEDIUM` \| `HIGH` | non | Indicatif uniquement ; défaut `MEDIUM`. |

### 4.2 Citation

| Champ | Type | Obligatoire | Contraintes |
|---|---|---|---|
| `resourceId` | string | au moins un des deux | Identifiant `resource=...` fourni dans PREUVES. |
| `passageId` | string \| null | au moins un des deux | Identifiant `passage=...` fourni dans PREUVES. |
| `quote` | string \| null | non | Extrait exact du texte de la preuve s'il est présent. |

Le validateur résout d'abord `passageId`, puis `resourceId`. Une citation qui ne
correspond à aucune preuve est refusée.

### 4.3 Exemple valide

```json
{
  "answer": "Une fraction représente une part d'un tout. Par exemple, 1/2 est la moitié d'un tout.",
  "steps": [
    "Identifier le tout",
    "Compter les parts égales"
  ],
  "citations": [
    {
      "resourceId": "RES-MATH-001",
      "passageId": "PASS-FRACTION-001",
      "quote": "Une fraction représente une part d'un tout."
    }
  ],
  "followUpQuestion": "Combien de parts représente 1/4 ?",
  "confidence": "HIGH"
}
```

### 4.4 Exemples invalides

- `{"steps":[]}` : `answer` manquant.
- `{"answer":""}` : réponse vide.
- `{"answer":"...","citations":[{"resourceId":"INVENTÉ"}]}` : citation inconnue.
- `{"answer":"...","citations":[{"resourceId":"RES-1","quote":"phrase absente"}]}` :
  citation non fidèle.
- `{"answer":"...","steps":[...9 étapes...]}` : trop d'étapes.
- Toute sortie contenant un `TutorTurn`, une note ou une action de tableau.

---

## 5. Pipeline de validation

```text
GenerationRequest
      │
      ▼
AiEnginePort.generate()
      │  rawText
      ▼
JsonTutorDraftParser
      │  TutorDraft ou RESPONSE_INVALID
      ▼
DeterministicResponseValidator
      │  ACCEPT / RETRY / FALLBACK / REJECT
      ▼
ValidatedResponse
      │
      ▼
TutorTurn + boardActions + suggestions
```

### Étapes déterministes

1. **Structure** : `answer` non vide, taille maximale, nombre d'étapes.
2. **Sécurité** : formulations interdites.
3. **Langue** : langue supportée ; le kirundi libre reste désactivé sans
   validateur fiable.
4. **Preuves** : citation obligatoire si la décision l'exige, résolution des
   identifiants, fidélité de la citation, sources autorisées.
5. **Pédagogie** : contraintes de la décision (longueur, solution complète,
   question de suivi, etc.).

Le validateur ne réécrit jamais silencieusement la réponse. Il accepte, demande
une régénération contrainte, ou impose un fallback.

### Réessai

En cas d'échec récupérable, l'Orchestrateur peut relancer une tentative avec une
instruction supplémentaire. Cette instruction rappelle le schéma, les limites de
longueur et les identifiants de preuve autorisés.

---

## 6. Fallback

Le fallback est **déterministe et hors modèle**. Il est appliqué si :

- le moteur est indisponible ou dépasse le timeout ;
- la sortie n'est pas un JSON exploitable ;
- la validation échoue après les tentatives autorisées ;
- les preuves sont absentes ou insuffisantes.

Règles :

- Si une preuve est disponible, la réponse reprend un extrait de la source et
  cite les passages utilisés.
- Si aucune preuve n'est disponible, le tuteur dit qu'il n'a pas trouvé de
  source vérifiée et propose de reformuler.
- Le fallback ne génère jamais de connaissance nouvelle.

---

## 7. Erreurs et reprise

| Situation | Code attendu | Reprise |
|---|---|---|
| Moteur absent ou en échec | `AI_ENGINE_UNAVAILABLE` | Fallback / message générique. |
| Dépassement de délai | `GENERATION_TIMEOUT` | Fallback. |
| JSON ou structure impossible | `RESPONSE_INVALID` | Réessai puis fallback. |
| Validation pédagogique échouée | `PEDAGOGICAL_VALIDATION_FAILED` | Réessai contraint puis fallback. |
| Contexte trop long | `CONTEXT_LIMIT_EXCEEDED` | Réduction du contexte. |
| Langue non supportée | `LANGUAGE_NOT_SUPPORTED` | Fallback source. |
| Annulation | `CANCELLED` | Aucun tour généré. |

Le moteur ne doit pas masquer une erreur en renvoyant un faux JSON valide.

---

## 8. Streaming

`stream()` émet des fragments de texte brut, puis un événement `Completed`
contenant la réponse complète. Seul `Completed.rawText` fait foi. Les fragments
`Delta` ne sont pas validés individuellement.

Les moteurs actuels n'implémentent pas encore le streaming token par token :
`OnDeviceAiEngine` et `OllamaAiEngine` génèrent le tour complet, puis émettent
un unique `Delta` suivi de `Completed`. Le contrat public reste compatible avec
un vrai streaming. `OnDeviceAiEngine` déclare `supportsStreaming = false`.

Le flux doit :

- pouvoir être annulé via `cancel(requestId)` ;
- terminer par `Completed` ou `Failed` ;
- ne jamais envoyer un `TutorTurn` ou un objet de domaine.

---

## 9. Versionnement

Toute modification incompatible du JSON nécessite un nouvel identifiant, par
exemple `tutor-draft-v2`, et une mise à jour simultanée :

1. du schéma JSON ;
2. de `TutorDraftContract` ;
3. du prompt ;
4. du parseur ;
5. du validateur ;
6. des tests de contrat.

Les champs facultatifs peuvent être ajoutés dans une version compatible, mais le
modèle ne doit pas les produire tant que le validateur ne les comprend pas.

---

## 10. Confidentialité et exécution locale

- Le prompt ne contient que le contexte nécessaire au tour courant.
- Aucune donnée de santé, identité complète ou historique inutile ne doit être
  envoyée au moteur.
- L'application Android ne déclare pas la permission `INTERNET` : aucun appel
  réseau n'est possible depuis l'APK.
- Le GGUF est embarqué dans les assets et copié une fois dans `filesDir` ; le
  runtime llama.cpp charge uniquement ce fichier local avec `setOffline(true)`.
- `OllamaAiEngine` n'est plus câblé dans l'application. Il peut être utilisé
  explicitement en test avec un serveur local, hors APK de démonstration.
- Les journaux ne doivent pas contenir le prompt complet ni la réponse brute en
  production.
- Les avertissements du validateur qui sont des diagnostics internes
  (`MISSING_EXAMPLE`, `LOW_CONFIDENCE`, etc.) ne sont pas affichés dans la
  bulle du tuteur. Seuls les avertissements de statut de source
  (`RECONSTRUCTED_CONTENT`, `CONTENT_IN_REVIEW`, `UNVERIFIED_CONTENT`,
  `FALLBACK_TO_SOURCE`, `SOURCE_UNAVAILABLE`) restent visibles, pour ne jamais
  présenter un contenu DRAFT/RECONSTRUCTED comme officiellement validé.
- Le statut de validation des citations est aussi ajouté au `TutorTurn` après
  génération et après fallback. Une réponse qui cite une preuve reconstruite
  porte donc toujours l'avertissement de provenance, même si le modèle n'a pas
  produit de texte à ce sujet. Les écrans Cours et Chapitre affichent la même
  mention à partir de `DemoChapter.contentNotice`.

---

## 11. Tests minimaux du contrat et du runtime

1. Le parseur accepte un brouillon complet et refuse un `answer` manquant.
2. Le prompt contient le schéma, les champs obligatoires et les règles de
   citation.
3. Le validateur refuse une citation absente ou inventée.
4. Une réponse valide produit un `TutorTurn` avec des `Citation` résolues.
5. Un timeout ou un JSON invalide produit le fallback source.
6. Le kirundi libre reste refusé tant que le validateur dédié n'existe pas.
7. Les capacités du moteur déclarent `tutor-draft-v1`.
8. Le moteur ne modifie ni la progression ni la correction des exercices.
9. `TutorDraftSchemaTest` vérifie le schéma chargé, les budgets, les citations
   contraintes aux preuves et l'extraction des identifiants.
10. Le test instrumenté `OnDeviceEndToEndTutorTest` vérifie la copie du GGUF,
    le chargement llama.cpp, le retrieval Education Core, le prompt réel, la
    génération, le parseur et la validation de bout en bout. Il est opt-in avec
    `-e runEndToEndTutor true`.
11. Le test réel `MWALIMU_QWEN_TEST=1` vérifie qu'Ollama/Qwen produit un
    `tutor-draft-v1` avec une citation résolvable. Il est désactivé par défaut
    pour que la suite reste exécutable sans serveur local.

---

## 12. Ce que ce contrat ne décide pas encore

- La qualité pédagogique et linguistique finale sur un jeu large et validé par
  des enseignants.
- Les performances et la mémoire sur téléphone 4 Go.
- La stratégie de quantification définitive.
- La présence éventuelle d'un mode cloud.
- Le format exact du prompt pour chaque modèle.

Le runtime applicatif du MVP **ne précharge plus le GGUF** : les questions de
cours sont servies par `LessonAnswerer`, les questions hors sujet par une
réponse de cadrage. Cette décision vient de la mesure du 8 novembre 2026 :
Bonsai 2B Q2_0 a produit 68 jetons en **229 s**, Qwen 0.5B en 3 à 9 s après
chargement. Si l'IA est réactivée, Qwen est placé devant Bonsai pour un tour
interactif ; Bonsai reste le meilleur sur le banc de reformulation mais doit
être mesuré sur arm64 4 Go avant toute présentation comme runtime de
production. Le modèle embarqué utilise une sortie minimale `{answer}` ; les
citations sont ajoutées par `OnDeviceAiEngine` à partir des preuves fournies,
puis validées par l'Orchestrateur. Détails : `docs/ai/LOCAL_TUTOR_LATENCY.md`.

---

## 13. Moteurs disponibles

### 13.1 Moteur embarqué `OnDeviceAiEngine`

- Module : `:ai:android`.
- Modèles : Bonsai 2 2B Q2_0 (546 689 504 octets), priorité qualité ;
  Qwen2.5-0.5B-Instruct Q4_K_M (491 400 032 octets), secours faible RAM.
- Sélection : `OnDeviceModelSelector` choisit Bonsai s'il est présent, que
  l'appareil n'est pas low-RAM et que `ActivityManager.MemoryInfo.totalMem >=
  3 Go`. Sinon Qwen. Le moteur essaie Qwen si le chargement de Bonsai échoue ;
  un seul modèle est chargé. Le banc d'évaluation peut forcer un modèle avec
  `-e modelId`.
- Sortie embarquée : schéma minimal `{"answer": "..."}`. `OnDeviceAiEngine`
  remplace le prompt de contrat complet par cette consigne, puis ajoute les
  citations des preuves réellement injectées. Le modèle ne produit donc jamais
  d'identifiant de citation inventé. `steps`, `followUpQuestion` et
  `confidence` ne sont générés que si la décision pédagogique l'exige.
- Runtime : AAR `net.ladenthin:llama-android:6.0.0`, vendorisé.
- Contexte : 4 096 tokens ; sortie 64 à 384 tokens.
- Qwen : température 0.2, top-p 0.9, top-k 40, repeat 1.1.
- Bonsai : non-thinking via `enable_thinking=false`, température 0.7, top-p
  0.80, top-k 20, repeat 1.0, presence 1.5. Ne pas appeler
  `withReasoningFormat(NONE)` avec `withJsonSchema` (échec des samplers dans
  l'AAR 6.0.0).
- Préchargement : copie de l'asset choisi dans `filesDir/models/` puis
  chargement.
- Aucun accès réseau ; l'APK ne déclare pas `INTERNET`.
- Schéma : `TutorDraftSchema.answerOnly` pour la génération embarquée, puis
  `TutorDraftSchema.constrain` reste disponible pour l'adaptateur Ollama. Le
  moteur ajoute les citations déterministes avant de rendre le
  `tutor-draft-v1` à l'Orchestrateur.

Build et installation :

```bash
./gradlew :app:assembleDebug --offline
$ANDROID_HOME/platform-tools/adb install -r \
  app/build/outputs/apk/debug/app-debug.apk
```

Détails : `docs/ai/ON_DEVICE_QWEN.md` et `docs/ai/ON_DEVICE_BONSAI.md`.

### 13.2 Adaptateur de test `OllamaAiEngine`

- Module : `:ai:engine`, non câblé dans `AppContainer`.
- Modèle : `qwen2.5-0.5b-q4km:latest`.
- Endpoint : `http://localhost:11434/api/chat`, via `adb reverse` si utilisé.
- Utile pour comparer le comportement HTTP et le schéma sans reconstruire
  l'APK.

Test réel explicite :

```bash
MWALIMU_QWEN_TEST=1 ./gradlew :ai:engine:test --offline
```

### 13.3 Contraintes communes

Pour compenser la petite taille du modèle, `TutorDraftSchema` resserre le schéma
**sans modifier le contrat de validation** :

- pour le moteur embarqué, la génération est limitée à `{"answer": "..."}` ;
  l'Orchestrateur reçoit ensuite les citations ajoutées par le moteur à partir
  des preuves réellement injectées ;
- pour l'adaptateur Ollama, `citations` reste obligatoire et limité à une seule
  référence résolvable, avec `resourceId` et `passageId` contraints aux
  identifiants de PREUVES et `quote` forcé à `null` ;
- `answer` est borné à 700 caractères ; `steps` à 3 étapes pour l'adaptateur
  complet ;
- quand le prompt exige une question de suivi, `followUpQuestion` devient une
  chaîne obligatoire.

La configuration applicative limite la récupération à 2 passages et 1 500
caractères de preuves, avec un timeout de 180 secondes pour le premier tour
embarqué. Ces réglages ne changent pas les valeurs par défaut de
l'Orchestrateur.

Le retrieval du tuteur est restreint aux contenus `LESSON` : les énoncés et les
choix d'exercices ne sont jamais injectés comme preuves. Sans ce filtre, un
petit modèle peut recopier un distracteur (« les paniers en roseau ») comme
s'il s'agissait d'un fait du texte. L'extrait de leçon est choisi par densité de
termes pondérée afin de renvoyer le paragraphe qui répond à la question, et non
la première occurrence d'un mot courant comme « lac ».

Le `ResponseValidator` reste l'autorité finale. Si le modèle produit un JSON
invalide, ne respecte pas les contraintes ou si les citations ne résolvent pas
les preuves, le tour est réessayé puis remplacé par le fallback source.

### Limites mesurées

- Waydroid x86_64, API 33 : copie + chargement en environ 5 à 10 secondes ;
  génération Qwen d'un tour en environ 5 à 19 secondes, génération Bonsai
  mesurée à 229 s pour 68 jetons (0,3 token/s) le 8 novembre 2026.
- PSS d'environ 640 Mo et RSS d'environ 720 Mo après chargement sur Waydroid
  pour Qwen ; Bonsai est plus volumineux et doit être mesuré sur la cible.
- Aucun test arm64 ni téléphone 4 Go à ce jour.
- Les deux modèles peuvent produire des maladresses linguistiques. Cela ne doit
  pas être présenté comme une validation pédagogique.
- L'annulation native du chat llama.cpp n'est pas disponible ; le moteur marque
  la requête et ignore son résultat.
