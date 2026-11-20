plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "bi.mwalimu.education.android"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":education:core"))
    api(project(":education:documents"))

    testImplementation(libs.junit)
}
