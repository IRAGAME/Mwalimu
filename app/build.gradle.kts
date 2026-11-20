plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "bi.mwalimu.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "bi.mwalimu.app"
        // Le runtime llama.cpp embarqué exige Android 9 (API 28).
        minSdk = 28
        targetSdk = 36
        // Les AAR vocaux contiennent quatre ABI ; on ne garde que celles
        // réellement distribuées/testées (téléphones arm64 et Waydroid x86_64).
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    androidResources {
        // Les modèles GGUF/ONNX sont déjà compressés et doivent rester lisibles
        // rapidement via AssetManager.
        noCompress += listOf("gguf", "onnx")
        // Ne jamais empaqueter un téléchargement de modèle interrompu.
        ignoreAssetsPatterns += "*.part"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    testOptions {
        unitTests.all {
            it.systemProperty(
                "education.contentDir",
                rootProject.file("app/src/main/assets/education").absolutePath,
            )
        }
    }
}

dependencies {
    implementation(project(":ai:android"))
    implementation(project(":ai:engine"))
    implementation(project(":education:android"))
    implementation(project(":orchestrator:runtime"))
    implementation(project(":voice:android"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(project(":orchestrator:testing"))

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)

}
