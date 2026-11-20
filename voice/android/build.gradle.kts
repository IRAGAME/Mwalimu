plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "bi.mwalimu.voice.android"
    compileSdk = 36

    defaultConfig {
        minSdk = 28
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    api(project(":voice:api"))

    // Runtime hors ligne : sherpa-onnx (ASR/TTS), sans dépendance de
    // phonémisation externe. L'AAR est vendorisé pour garder le build
    // reproductible hors ligne.
    implementation(files("libs/sherpa-onnx-2.0.1.aar"))
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
