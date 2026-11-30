# MWALIMU — Third-party notices

Ce fichier recense les composants tiers embarqués dans l'APK de démonstration.
Les textes de licence complets restent disponibles auprès des projets amont.

## Modèle Qwen

- **Qwen2.5-0.5B-Instruct**, quantification Q4_K_M.
- Fichier : `app/src/main/assets/models/qwen2.5-0.5b-instruct-q4_k_m.gguf`.
- SHA-256 : `969a560cd5d289a304ed169d293a9c6687c088ac5390077690d7e567cc938ee7`.
- Source : modèle `qwen2.5-0.5b-q4km:latest` du registre Ollama local, dérivé de
  [Qwen/Qwen2.5-0.5B-Instruct](https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct).
- Licence : **Apache License 2.0**.
  <https://www.apache.org/licenses/LICENSE-2.0>

## Modèle Bonsai 2 2B (qualité prioritaire)

- **Ternary Bonsai 2 2B**, quantification `Q2_0`.
- Fichier : `app/src/main/assets/models/Ternary-Bonsai-2-2B-Q2_0.gguf`.
- Taille : 546 689 504 octets.
- SHA-256 : `c2893fa6f951daee8b7263d5f49b455e57989ef56417a22125b03566dc560650`.
- **Embarqué dans l'APK de démonstration** ; le GGUF n'est pas versionné dans
  le dépôt et doit être récupéré avec `tools/fetch_bonsai_model.sh`.
- Mesuré sur Waydroid x86_64 : chargé, JSON valide et reformulation ancrée
  nettement meilleure que Qwen 0.5B. La latence reste élevée et doit être
  mesurée sur arm64 4 Go avant toute distribution. Voir
  `docs/ai/ON_DEVICE_BONSAI.md`.
- Source : <https://huggingface.co/prism-ml/Ternary-Bonsai-2-2B-gguf>.
- Licence : **Apache License 2.0**.
  <https://www.apache.org/licenses/LICENSE-2.0>

## Runtime llama.cpp

- **net.ladenthin:llama-android:6.0.0** (AAR précompilé).
- Fichier : `ai/android/libs/repo/net/ladenthin/llama-android/6.0.0/llama-android-6.0.0.aar`.
- SHA-256 : `48ecaa34b57bda4f3f8e18c7591561a55fa79705250ba514004a13aa925ae0ec`.
- Projet : <https://github.com/bernardladenthin/java-llama.cpp>
- Contient llama.cpp et les backends ggml CPU pour `arm64-v8a` et `x86_64`.
- Licence : **MIT** (wrapper et llama.cpp).

## Runtime vocal sherpa-onnx

- **sherpa-onnx 2.0.1** (AAR Android vendorisé).
- Fichier : `voice/android/libs/sherpa-onnx-2.0.1.aar`.
- SHA-256 : `a8d09d1d32f3eb8520482c6d3d43fae674681c5b050385967c70a3c2c9bf0ee7`.
- Projet : <https://github.com/k2-fsa/sherpa-onnx>
- Licence : **Apache License 2.0**.
- L'AAR contient ONNX Runtime (**MIT**) et les natives `arm64-v8a`,
  `armeabi-v7a`, `x86` et `x86_64` ; l'application ne distribue que
  `arm64-v8a` et `x86_64`.

## Modèle TTS Supertonic 3 français

- **Supertonic 3**, export sherpa-onnx int8, 44 100 Hz, 10 voix.
- Fichiers embarqués dans `app/src/main/assets/voice/tts/` :
  - `duration_predictor.onnx` : 3 700 147 B, SHA-256
    `c3eb91414d5ff8a7a239b7fe9e34e7e2bf8a8140d8375ffb14718b1c639325db` ;
  - `text_encoder.onnx` : 36 416 150 B, SHA-256
    `c7befd5ea8c3119769e8a6c1486c4edc6a3bc8365c67621c881bbb774b9902ff` ;
  - `vector_estimator.onnx` : 78 400 833 B, SHA-256
    `20cd86fa5c6effedfda0e7cffe5b0569ca401c440a0c3a1d72bf39286c0db3fd` ;
  - `vocoder.onnx` : 25 991 073 B, SHA-256
    `e923d60f53f95eb1ce235f1dc33ec56d9c057823c96fa6f8acf98f32b0da6152` ;
  - `tts.json` : 8 253 B, SHA-256
    `42078d3aef1cd43ab43021f3c54f47d2d75ceb4e75f627f118890128b06a0d09` ;
  - `unicode_indexer.bin` : 262 144 B, SHA-256
    `8402ca48e5189a8950138580b0fff64db6f072f24ac07cd54ba8b2fbb9883b30` ;
  - `voice.bin` : 517 168 B, SHA-256
    `67d5209b0ee8ce6c74105ffbe12fe6a7628aea3b4ba2fcb308a4a67938a93ce8`.
- Source : <https://huggingface.co/threebobss/supertonic-3-tts-int8-sherpa>,
  ré-export du modèle **Supertonic 3** de Supertone Inc.
  (<https://huggingface.co/Supertone/supertonic-3>).
- L'export int8 est une quantification produite par le projet sherpa-onnx
  (`sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2`), et non le modèle
  fp32 original. Le fichier `voice.bin` contient les dix styles de voix.
- Licence : **BigScience Open RAIL-M** (`openrail`). Le texte complet est
  embarqué dans `app/src/main/assets/licenses/supertonic-3-LICENSE.txt`.
  L'attribution à Supertone Inc. et au projet sherpa-onnx est requise. Les
  restrictions d'usage de la licence OpenRAIL-M s'appliquent à l'usage du
  modèle et à la diffusion des contenus générés.
- La dépendance `piper-phonemize` / eSpeak NG a été retirée : le moteur TTS
  n'utilise plus de phonémisation GPL-3.0.

## Modèle ASR Kroko français

- **sherpa-onnx-streaming-zipformer-fr-kroko-2025-08-06**.
- Fichiers : `app/src/main/assets/voice/asr/{encoder,decoder,joiner}.onnx` et
  `tokens.txt`.
- SHA-256 :
  - encodeur : `e02facae1daf6f1f13da67ea3ace7c722516d0868d1768d78c0580bc22cc0c5b`
  - décodeur : `6aed547570e3ab5afc05429a017cedd3a056c16df3baa5703f02461cefa25bac`
  - joiner : `a51eec759bcdcaae2614686fa2a8b57417b2d420dd55a5a5558b388d35a9b2b6`
  - tokens : `fedfb9c844bfb2bf14171f8184863e3d617b815a8667bdd9fc9a3149fde73298`
- Source : <https://huggingface.co/Banafo/Kroko-ASR> et archive
  `sherpa-onnx-streaming-zipformer-fr-kroko-2025-08-06.tar.bz2` du projet
  sherpa-onnx.
- **Licence à confirmer avant distribution.** La fiche actuelle de Banafo
  présente les modèles communautaires `.data` comme **CC-BY-SA**, mais les
  anciens fichiers `.onnx` de cette génération ont pu être diffusés sous des
  conditions non commerciales. Attribution : Banafo / Kroko-ASR. Ne pas
  redistribuer commercialement sans clarification juridique.

## Dépendances Java du runtime

| Composant | Version | Licence |
| --- | --- | --- |
| Jackson Databind | 2.22.4 | Apache License 2.0 |
| Jackson Core | 2.22.4 | Apache License 2.0 |
| Jackson Annotations | 2.22 | Apache License 2.0 |
| SLF4J API | 2.0.20 | MIT |
| Checker Framework `checker-qual` | 4.3.1 | MIT |

Les jars correspondants sont vendorisés dans `ai/android/libs/`.

## AndroidX, Jetpack Compose et Kotlin

L'application utilise AndroidX, Jetpack Compose, Kotlin et kotlinx.coroutines
sous leurs licences respectives (Apache License 2.0 pour AndroidX/Compose,
Apache License 2.0 pour Kotlin). Ces composants ne sont pas recopiés dans ce
dépôt.
