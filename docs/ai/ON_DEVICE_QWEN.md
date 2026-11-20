# MWALIMU — modèles IA embarqués sur Android

> **Mise à jour du 8 novembre 2026.** La mesure Waydroid a changé la décision
> d'exploitation : Bonsai 2B Q2_0 a produit 68 jetons en **229 s**, tandis que
> Qwen 0.5B produit une réponse en **3 à 9 s** après chargement. Le MVP ne
> charge plus le GGUF par défaut : les questions de cours sont servies par
> `LessonAnswerer` et les questions hors sujet par une réponse de cadrage.
> Voir `docs/ai/LOCAL_TUTOR_LATENCY.md`.

Statut : **Bonsai 2 2B Q2_0 reste le modèle de qualité sur le banc, mais sa
latence CPU mesurée sur Waydroid (229 s pour 68 jetons) le rend inutilisable
pour un tour interactif sur la cible 4 Go. Qwen 0.5B est le modèle de secours
si l'IA est réactivée ; le MVP actuel répond de façon déterministe depuis la
leçon. Revue pédagogique et mesures sur appareil réel encore à faire.**

Ce document décrit le runtime local ajouté à l'APK. Il complète
`docs/ai/AI_ENGINE_CONTRACT.md` : le contrat de sortie, la validation et le
fallback restent inchangés. Bonsai est détaillé dans
`docs/ai/ON_DEVICE_BONSAI.md`.

---

## 1. Architecture

```text
app
 ├─ MwalimuApp / AppContainer
 │   ├─ OnDeviceModelSelector (:ai:android)
 │   │    └─ décrit les candidats selon la RAM ; l'application place Qwen
 │   │       devant Bonsai pour un tour interactif
 │   └─ OnDeviceAiEngine (:ai:android) ── AiEnginePort
 │        (non préchargé par défaut dans le MVP : voir
 │         docs/ai/LOCAL_TUTOR_LATENCY.md)
 │        ├─ TutorDraftSchema (:ai:engine)
 │        ├─ sortie minimale {answer} + citations déterministes
 │        ├─ assets/models/{qwen2.5-0.5b-instruct-q4_k_m,Ternary-Bonsai-2-2B-Q2_0}.gguf
 │        └─ llama-android 6.0.0 (AAR vendorisé)
 └─ DefaultMwalimuOrchestrator
      ├─ prompt borné + preuves
      ├─ parsing et validation `tutor-draft-v1`
      └─ fallback source déterministe
```

Le moteur ne fait que produire un `TutorDraft`. L'Orchestrateur choisit la
stratégie, fournit les preuves, valide la sortie et applique le fallback.

### Modules

| Élément | Rôle |
| --- | --- |
| `ai/android/src/main/kotlin/bi/mwalimu/ai/android/OnDeviceAiEngine.kt` | Copie du GGUF, chargement llama.cpp, sortie minimale, citations déterministes, erreurs structurées. |
| `ai/android/src/main/kotlin/bi/mwalimu/ai/android/OnDeviceModelSpec.kt` | Catalogue des GGUF, profils d'échantillonnage et sélection selon la RAM. |
| `ai/engine/.../TutorDraftSchema.kt` | Schémas Ollama complet et embarqué minimal (`answer`), longueurs et question de suivi. |
| `ai/android/libs/repo/net/ladenthin/llama-android/6.0.0/` | AAR précompilé arm64-v8a + x86_64. |
| `app/src/main/assets/models/` | GGUF embarqué, stocké non compressé dans l'APK. |
| `app/src/main/java/bi/mwalimu/app/MwalimuApp.kt` | Câblage du moteur et préchargement. |

`OllamaAiEngine` reste dans `:ai:engine` comme adaptateur de test HTTP, mais
`AppContainer` ne l'utilise plus.

---

## 2. Modèles et licences

### Qwen2.5-0.5B-Instruct (modèle de secours si l'IA est réactivée)

- Quantification : **Q4_K_M**.
- Fichier : `qwen2.5-0.5b-instruct-q4_k_m.gguf`.
- Taille : **491 400 032 octets** (environ 469 Mio).
- SHA-256 :
  `969a560cd5d289a304ed169d293a9c6687c088ac5390077690d7e567cc938ee7`.
- Provenance : modèle Ollama local `qwen2.5-0.5b-q4km:latest`, dont le blob a
  été copié dans les assets.
- Licence amont : Apache 2.0 (Qwen2.5-0.5B-Instruct). Voir
  `THIRD_PARTY_NOTICES.md`.

### Bonsai 2 2B (qualité de banc, latence mesurée trop élevée)

- Quantification : **Q2_0** uniquement.
- Fichier : `Ternary-Bonsai-2-2B-Q2_0.gguf`.
- Taille : **546 689 504 octets**.
- SHA-256 :
  `c2893fa6f951daee8b7263d5f49b455e57989ef56417a22125b03566dc560650`.
- Licence : Apache 2.0.
- Source : <https://huggingface.co/prism-ml/Ternary-Bonsai-2-2B-gguf>.
- Mesuré sur Waydroid x86_64 le 8 novembre 2026 : **229 407 ms** pour
  68 jetons (prompt 722), soit environ 0,3 token/s. Les anciens essais donnaient
  66 à 106 s par réponse courte. Qualité ancrée nettement meilleure que Qwen
  sur le banc de reformulation, mais latence incompatible avec un tour
  interactif sur la cible 4 Go. Voir `docs/ai/LOCAL_TUTOR_LATENCY.md`.

`OnDeviceModelSelector` conserve son ordre de qualité (Bonsai d'abord sur un
appareil non low-RAM avec au moins 3 Go), mais **l'application place Qwen en
premier** pour un tour interactif : `latencyFirst()` dans `MwalimuApp` applique
la mesure Bonsai 229 s / Qwen 3 à 9 s. Le moteur reçoit un seul GGUF à la fois.
Le banc d'évaluation peut forcer un modèle avec `-e modelId`.

Dans le MVP actuel, `useOnDeviceAiForOpenQuestions = false` : le moteur n'est
même pas préchargé. Les questions de cours passent par `LessonAnswerer` ; les
questions hors sujet reçoivent une réponse de cadrage immédiate. Voir
`docs/ai/LOCAL_TUTOR_LATENCY.md`.

Les GGUF sont déclarés dans `androidResources.noCompress += "gguf"` : ils
restent stockés, ce qui permet à `AssetFileDescriptor` de connaître leur taille
et évite une double compression inutile.

---

## 3. Runtime llama.cpp

L'AAR `net.ladenthin:llama-android:6.0.0` est vendorisé pour garantir un build
hors ligne et reproductible. Il contient :

- `classes.jar` avec l'API `net.ladenthin.llama.*` ;
- les bibliothèques natives `arm64-v8a` et `x86_64` ;
- `minSdkVersion 28` ;
- le support de `ChatRequest`, `InferenceParameters.withJsonSchema`,
  `withNPredict`, `withTemperature`, etc.

Dépendances runtime vendorisées : Jackson 2.22.4, SLF4J 2.0.20 et
`checker-qual` 4.3.1. Les jars sont dans `ai/android/libs/`.

### Paramètres de génération

| Paramètre | Qwen | Bonsai |
| --- | --- | --- |
| Contexte | 4 096 tokens | 4 096 tokens |
| Sortie maximale | 384 tokens (minimum 64) | 384 tokens (minimum 64) |
| Température | 0.2 (tour) | 0.7 |
| Top-P | 0.9 (tour) | 0.80 |
| Top-K | 40 | 20 |
| Repeat penalty | 1.1 | 1.0 |
| Repeat last N | défaut | 64 |
| Presence penalty | défaut | 1.5 |
| `enable_thinking` | non envoyé | `false` |
| Threads | 1 à 4 selon `availableProcessors()` | idem |
| Batch | 512 | 512 |
| GPU layers | 0 (CPU) | 0 (CPU) |
| Seed | 42 | 42 |

Le chat utilise le template du GGUF via `ChatRequest`. Pour Bonsai,
`withChatTemplateKwargs(mapOf("enable_thinking" to "false"))` évite le
raisonnement long. Ne pas ajouter `withReasoningFormat(NONE)` : combiné à
`withJsonSchema`, il provoque `Failed to initialize samplers` dans
`llama-android:6.0.0`.

Le schéma envoyé au runtime est volontairement minimal :
`{"answer": "..."}`. Le prompt complet `tutor-draft-v1` est remplacé pour le
moteur embarqué ; `OnDeviceAiEngine` ajoute ensuite les citations à partir des
preuves réellement fournies. Cela réduit le nombre de tokens générés, empêche
le modèle d'inventer un identifiant de citation et évite les étapes méta
inutiles. Le parseur et le validateur de l'Orchestrateur voient toujours un
`tutor-draft-v1` complet.

---

## 4. Premier lancement

Dans le MVP, `MwalimuApp` **ne lance pas** `OnDeviceAiEngine.prepare()` : le
tuteur est déterministe et le GGUF n'est pas copié ni chargé. Le mécanisme
ci-dessous ne s'applique que si `useOnDeviceAiForOpenQuestions` est repassé à
`true`.

1. Le modèle est cherché dans `filesDir/models/`.
2. Si sa taille ne correspond pas à l'asset, il est copié dans un fichier
   `${nom}.part`, synchronisé, vérifié, puis renommé.
3. Le modèle est chargé par `LlamaModel` avec le contexte et les threads
   configurés.

Avantages :

- l'asset reste dans l'APK et peut être remplacé par une mise à jour ;
- le chemin natif est un vrai fichier du stockage privé ;
- une copie interrompue ne corrompt pas le modèle ;
- le préchargement évite de payer la copie au premier tour.

Coût observé sur Waydroid x86_64 : copie et chargement en environ **5 à 10
secondes** selon la charge de l'hôte, pour un processus à environ **640 Mo de
PSS** et **720 Mo de RSS** après le chargement (mesure Waydroid, pas téléphone).

---

## 5. Exécution hors ligne

L'application n'a plus la permission `INTERNET` et n'embarque plus de
configuration réseau. Aucun `adb reverse`, Ollama ou serveur local n'est requis.

Vérification :

```bash
adb shell dumpsys package bi.mwalimu.app | grep INTERNET
# aucune sortie
```

Le runtime llama.cpp est chargé depuis les bibliothèques natives de l'APK ;
`ModelParameters.setOffline(true)` est utilisé pour éviter tout téléchargement.

---

## 6. Build et installation

```bash
./gradlew :app:assembleDebug --offline
$ANDROID_HOME/platform-tools/adb install -r \
  app/build/outputs/apk/debug/app-debug.apk
```

L'APK debug pèse environ **910 Mo** avec Qwen seul, modèles vocaux inclus.
Avec Bonsai à la place de Qwen, compter environ **960 Mo** ; avec les deux,
environ **1,4 Go**. Prévoir de la place pour :

- l'APK ;
- les bibliothèques natives extraites par Android ;
- la copie du GGUF choisi dans `filesDir` (491 400 032 octets pour Qwen,
  546 689 504 pour Bonsai) ;
- les copies privées des modèles vocaux (environ 215 Mo).

`minSdk` est **28** (Android 9) à cause de l'AAR. Waydroid API 33 et le
téléphone cible sont compatibles.

L'APK contient uniquement `arm64-v8a` et `x86_64` (filtres ABI) pour limiter
la taille des bibliothèques natives Qwen et vocales. Des splits ABI pourront
être ajoutés ultérieurement ; ce n'est pas fait dans ce MVP afin de conserver
un seul APK de test.

---

## 7. Validation et fallback

Le moteur ne valide pas la pédagogie. Il complète la réponse minimale avec les
citations déterministes, puis renvoie un `tutor-draft-v1` ; le pipeline reste :

```text
OnDeviceAiEngine.generate()
  → TutorDraftParser
  → ResponseValidator
  → TutorTurn ou fallback source
```

Cas d'erreur mappés :

- copie ou chargement impossible → `AI_ENGINE_UNAVAILABLE` ;
- sortie vide → `RESPONSE_INVALID` ;
- délai dépassé → `GENERATION_TIMEOUT` géré par la passerelle de
  l'Orchestrateur ;
- annulation → `CANCELLED`.

Le chat natif de l'AAR ne prend pas de jeton d'annulation. `cancel(requestId)`
marque donc la requête et ignore son résultat ; le timeout et le fallback de
l'Orchestrateur restent la protection principale.

---

## 8. Résultats mesurés

### Banc ancré `OnDeviceReformulationEvaluationTest`

Sur Waydroid x86_64, API 33, 4 threads, `ctx=4096`, avec le vrai prompt de
l'Orchestrateur et des extraits réels de `BI-G6-FRA-001` :

| Modèle | Latences | Tokens sortie | JSON | Qualité |
| --- | --- | ---: | :---: | --- |
| Bonsai Q2_0 | 106,5 / 66,6 / 66,3 / 70,0 s | 43 / 32 / 54 / 39 | 4/4 | ancré, quatre pays corrects, menaces et actions correctes ; quelques maladresses |
| Qwen 0.5B | 18,9 / 8,7 / 5,2 / 8,0 s | 17 / 60 / 16 / 42 | 4/4 | incomplet, hors sujet ou anglais (« four pays de l'île de Tanganyika », « érosion » seul) |

Bonsai reste le meilleur sur ce banc de qualité, mais sa latence mesurée sur
Waydroid (229 s pour 68 jetons lors de la mesure du 8 novembre) le rend
inutilisable pour un tour interactif sur la cible 4 Go. Le MVP ne le précharge
donc pas et répond depuis la leçon. Qwen reste le secours si l'IA est
réactivée. La latence sur arm64 4 Go reste à mesurer.

L'ancien banc `OnDeviceTutorEvaluationTest` (questions ouvertes) reste
disponible comme test de stress. Ses anciens résultats ne doivent pas servir à
rejeter Bonsai pour la reformulation ancrée ; les détails sont dans
`docs/ai/ON_DEVICE_BONSAI.md`.

---

## 9. Limites connues

- Aucun test sur téléphone arm64 ni sur le Nokia C32 4 Go.
- Aucune mesure de batterie, de température ou de temps de premier lancement
  sur appareil physique.
- L'APK est volumineux (~910 Mo avec Qwen seul ; ~1,4 Go avec Qwen et Bonsai,
  modèles vocaux inclus) ; les splits ABI ne sont pas encore configurés. Bonsai
  reste embarqué pour le banc et le mode qualité ; sa présence dans un APK de
  distribution devra être tranchée après les mesures arm64 et la revue de
  licences.
- La copie initiale duplique le GGUF dans le stockage privé.
- L'annulation native n'est pas réelle ; seule la collecte du résultat est
  annulée.
- Bonsai et Qwen restent de petits modèles. Aucun contenu kirundi validé,
  aucune revue enseignante.
- Le streaming token par token n'est pas implémenté : le moteur émet un
  `Delta` complet puis `Completed`.
- Bonsai 2 2B a été chargé et évalué sur Waydroid x86_64, mais pas sur
  l'appareil arm64 4 Go cible. Le mode `Q2_0`, le non-thinking et la qualité
  ancrée sont prouvés sur Waydroid uniquement ; la latence arm64 reste à
  mesurer avant toute présentation comme runtime de production.
