# Runtime llama.cpp vendorisé

Ce dossier contient les artefacts nécessaires à `:ai:android` pour construire
l'APK hors ligne. **Ne pas modifier** les binaires ; mettre à jour le POM et les
dépendances ensemble.

## AAR local

```text
repo/net/ladenthin/llama-android/6.0.0/llama-android-6.0.0.aar
repo/net/ladenthin/llama-android/6.0.0/llama-android-6.0.0.pom
```

- Version : `net.ladenthin:llama-android:6.0.0`
- Source : Maven Central / projet java-llama.cpp.
- Licence : MIT.
- ABI : `arm64-v8a`, `x86_64`.
- `minSdk` imposé par l'AAR : 28.
- SHA-256 de l'AAR :
  `48ecaa34b57bda4f3f8e18c7591561a55fa79705250ba514004a13aa925ae0ec`.

Le dépôt local est déclaré en premier dans `settings.gradle.kts` pour que
Gradle le résolve avant Maven Central.

## Jars runtime

| Fichier | Licence |
| --- | --- |
| `jackson-databind-2.22.4.jar` | Apache 2.0 |
| `jackson-core-2.22.4.jar` | Apache 2.0 |
| `jackson-annotations-2.22.jar` | Apache 2.0 |
| `slf4j-api-2.0.20.jar` | MIT |
| `checker-qual-4.3.1.jar` | MIT |

Ces jars ne sont pas exposés par le POM vendorisé ; ils sont déclarés
explicitement dans `ai/android/build.gradle.kts`.

Voir aussi `THIRD_PARTY_NOTICES.md` à la racine.
