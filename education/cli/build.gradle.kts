plugins {
    application
    alias(libs.plugins.kotlin.jvm)
}

kotlin {
    jvmToolchain(17)
}

application {
    applicationName = "education-cli"
    mainClass.set("bi.mwalimu.education.cli.MainKt")
}

tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir
}

dependencies {
    implementation(project(":education:core"))
    implementation(project(":education:documents"))

    testImplementation(libs.junit)
}
