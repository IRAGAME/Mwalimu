# Publication du dépôt MWALIMU

Statut : **publié sur `IRAGAME/Mwalimu`, branche `android` — 30 novembre 2026**

Ce document décrit ce qui peut être publié, ce qui doit rester externe et les
vérifications à faire avant le premier push. Il ne remplace pas la validation
pédagogique, linguistique ou juridique des contenus et des modèles.

## 1. Contenu publiable

Le dépôt final contient :

- le code Kotlin/Android et les modules Gradle ;
- les contenus pédagogiques JSON de `app/src/main/assets/education/` ;
- les tests et les scripts de validation ;
- la documentation produit, technique et de conception ;
- les AAR de runtime vendorisés :
  - `voice/android/libs/sherpa-onnx-2.0.1.aar` ;
  - `ai/android/libs/repo/.../llama-android-6.0.0.aar` ;
- les notices de licences et les textes de licence embarqués.

Les deux modules restent `DRAFT` / `RECONSTRUCTED`. Leur présence dans le
dépôt ne vaut pas validation enseignante.

## 2. Artefacts exclus

Ne jamais versionner ni pousser :

```text
app/src/main/assets/models/     GGUF Qwen et Bonsai
app/src/main/assets/voice/      modèles ASR et TTS
ressources/                     manuels et PDF non publiables
*.apk, *.aab, *.ap_, *.dex
**/build/, .gradle/, .kotlin/
.idea/, local.properties
*.log, hs_err_pid*.log
```

Les motifs correspondants sont déjà dans `.gitignore`. Vérifier malgré tout
avec `git ls-files` : un fichier ajouté avant la mise à jour du `.gitignore`
resterait suivi.

Les PDF de `docs/product/` sont des documents de projet, pas des manuels
officiels. Ils peuvent être publiés si leur diffusion est acceptée par le
porteur produit.

## 3. Modèles externes

Les modèles sont distribués séparément, par exemple dans une GitHub Release ou
un stockage externe. L'APK ne doit pas être joint au dépôt.

### 3.1 Bonsai 2 2B — optionnel

- destination : `app/src/main/assets/models/Ternary-Bonsai-2-2B-Q2_0.gguf` ;
- taille : 546 689 504 octets ;
- SHA-256 : `c2893fa6f951daee8b7263d5f49b455e57989ef56417a22125b03566dc560650` ;
- récupération : `./tools/fetch_bonsai_model.sh` ;
- licence : Apache-2.0.

### 3.2 Qwen 2.5 0.5B — optionnel

- destination : `app/src/main/assets/models/qwen2.5-0.5b-instruct-q4_k_m.gguf` ;
- taille : 491 400 032 octets ;
- SHA-256 : `969a560cd5d289a304ed169d293a9c6687c088ac5390077690d7e567cc938ee7` ;
- provenance et licence : `docs/ai/ON_DEVICE_QWEN.md` ;
- licence : Apache-2.0.

Le MVP actuel ne charge pas le LLM : `useOnDeviceAiForOpenQuestions = false`.
Ces fichiers ne sont donc pas nécessaires pour utiliser le tuteur déterministe.

### 3.3 Voix française — nécessaire pour la voix

Les archives sont téléchargeables depuis les releases sherpa-onnx. Les
fichiers doivent être placés dans les assets avant la construction de l'APK.

#### ASR Kroko

```bash
curl -L -o /tmp/kroko.tar.bz2 \
  https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-streaming-zipformer-fr-kroko-2025-08-06.tar.bz2
mkdir -p app/src/main/assets/voice/asr
tar -xjf /tmp/kroko.tar.bz2 -C /tmp
cp /tmp/sherpa-onnx-streaming-zipformer-fr-kroko-2025-08-06/{encoder,decoder,joiner}.onnx \
   /tmp/sherpa-onnx-streaming-zipformer-fr-kroko-2025-08-06/tokens.txt \
   app/src/main/assets/voice/asr/
```

- destination : `app/src/main/assets/voice/asr/` ;
- SHA-256 : voir `THIRD_PARTY_NOTICES.md` ;
- **licence à clarifier avant distribution** ; ne pas redistribuer
  commercialement sans vérification juridique.

#### TTS Supertonic 3

```bash
curl -L -o /tmp/supertonic.tar.bz2 \
  https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2
mkdir -p app/src/main/assets/voice/tts
tar -xjf /tmp/supertonic.tar.bz2 -C /tmp
SRC=/tmp/sherpa-onnx-supertonic-3-tts-int8-2026-05-11
DEST=app/src/main/assets/voice/tts
for file in duration_predictor text_encoder vector_estimator vocoder; do
  cp "$SRC/$file.int8.onnx" "$DEST/$file.onnx"
done
cp "$SRC/tts.json" "$SRC/unicode_indexer.bin" "$SRC/voice.bin" "$DEST/"
```

- destination : `app/src/main/assets/voice/tts/` ;
- SHA-256 : voir `THIRD_PARTY_NOTICES.md` ;
- licence : **BigScience Open RAIL-M** ; attribution à Supertone Inc. et
  restrictions d'usage à respecter.

### 3.4 Vérification après installation

```bash
sha256sum app/src/main/assets/models/*.gguf
sha256sum app/src/main/assets/voice/asr/*
sha256sum app/src/main/assets/voice/tts/*
```

Comparer avec `THIRD_PARTY_NOTICES.md`. Un fichier de taille ou de hash
différent ne doit pas être publié ni embarqué dans un APK de recette.

## 4. Vérifications avant push

Depuis la racine du dépôt :

```bash
git status --short --branch
git ls-files | wc -l
git ls-files -z | xargs -0 -r du -h | sort -h | tail -30
git ls-files | grep -Ei '\.(apk|aab|gguf|onnx|tflite|bin|part)$|(^|/)(models|voice)/|(^|/)ressources/'
git grep -nIE '(api[_-]?key|secret|token|password|passwd|BEGIN (RSA|OPENSSH|EC) PRIVATE KEY|ghp_|github_pat_)' \
  -- ':!*.pdf' ':!*.aar' ':!*.jar' ':!*.wav'
```

Attendu :

- aucun APK, AAB, GGUF, ONNX ou manuel de `ressources/` ;
- aucun secret, jeton ou chemin personnel dans les fichiers suivis ;
- aucun fichier de plus de 100 Mo (limite GitHub) ;
- les deux AAR restent sous la limite de 50 Mo recommandée par GitHub ;
- l'arbre Git est propre après le commit de préparation.

Vérifier aussi que les fichiers `*.gguf` et `*.onnx` ne sont pas suivis, même
si `.gitignore` les exclut :

```bash
git check-ignore -v \
  app/src/main/assets/models/exemple.gguf \
  app/src/main/assets/voice/asr/exemple.onnx \
  ressources/exemple.pdf
```

## 5. Tests de sortie

```bash
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --offline
./tools/validate.sh
```

Le dernier passage connu :

- compilation `:app` : **BUILD SUCCESSFUL** ;
- tests unitaires `:app` : **23 tests, 0 échec** ;
- `./tools/validate.sh` : **PASS**, 43 PASS, 0 FAIL, 0 WARN.

Ces résultats doivent être rafraîchis après toute modification de code ou de
contenu. Un APK de recette peut être construit localement, mais ne doit pas
être poussé.

## 6. Dépôt cible

Le dépôt retenu est **`IRAGAME/Mwalimu`**, sur la nouvelle branche **`android`**.
Le push a été effectué sans `--force` :

```text
f709e31 chore(release): preparer la publication sans modeles lourds
```

La branche `main` du fork frontend reste inchangée
(`b4132d4`) : le prototype visuel n'a pas été écrasé. La branche `android`
contient l'historique de l'application Compose.

Ne pas faire de `push --force` sur `main` sans accord explicite : cela
remplacerait le prototype visuel.

## 7. Vérification après push

Effectué sur `IRAGAME/Mwalimu` :

- branche `android` créée, branche `main` du fork inchangée ;
- aucun `gguf`, `onnx`, `apk`, `aab` ni fichier de
  `app/src/main/assets/models/` ou `app/src/main/assets/voice/` dans l'arbre
  distant ;
- aucun manuel de `ressources/` dans l'arbre distant ;
- plus gros fichiers suivis : AAR `sherpa-onnx` (49,4 Mo) et AAR
  `llama-android` (35,1 Mo), sous les limites GitHub.

À faire plus tard si nécessaire :

- publier une release séparée pour les modèles, avec les licences et les
  checksums ;
- conserver l'APK de recette hors du dépôt ;
- documenter toute validation enseignante ultérieure et mettre à jour les
  statuts `DRAFT` / `RECONSTRUCTED` avant de présenter le contenu comme validé.
