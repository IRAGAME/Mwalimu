plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "bi.mwalimu.ai.android"
    compileSdk = 36

    defaultConfig {
        // Le runtime natif llama.cpp de l'AAR exige Android 9 (API 28).
        minSdk = 28
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    // Contrat AiEnginePort, schéma tutor-draft-v1 et helpers communs.
    api(project(":ai:engine"))

    // Runtime llama.cpp Android précompilé : arm64-v8a et x86_64.
    // L'AAR et ses dépendances runtime sont vendorisés pour que le build
    // reste reproductible et exécutable hors ligne.
    implementation("net.ladenthin:llama-android:6.0.0")
    implementation(
        files(
            "libs/jackson-databind-2.22.4.jar",
            "libs/jackson-core-2.22.4.jar",
            "libs/jackson-annotations-2.22.jar",
            "libs/slf4j-api-2.0.20.jar",
            "libs/checker-qual-4.3.1.jar",
        ),
    )
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
}
