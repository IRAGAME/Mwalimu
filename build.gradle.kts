import org.gradle.api.artifacts.ProjectDependency

// Top-level build file for MWALIMU.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

val orchestratorDependencyRules = mapOf(
    ":orchestrator:api" to emptySet<String>(),
    ":orchestrator:core" to setOf(":orchestrator:api"),
    ":orchestrator:runtime" to setOf(":orchestrator:api", ":orchestrator:core", ":education:core"),
    ":orchestrator:testing" to setOf(":orchestrator:api"),
)

val checkOrchestratorDependencies = tasks.register("checkOrchestratorDependencies") {
    group = "verification"
    description = "Checks allowed project dependencies between Orchestrator modules."
    doLast {
        val productionConfigurations = setOf("api", "implementation", "compileOnly", "runtimeOnly")
        val violations = mutableListOf<String>()

        orchestratorDependencyRules.forEach { (modulePath, allowedDependencies) ->
            val moduleProject = project(modulePath)
            val declaredDependencies = moduleProject.configurations
                .matching { it.name in productionConfigurations }
                .flatMap { configuration ->
                    configuration.dependencies
                        .withType(ProjectDependency::class.java)
                        .map { it.path }
                }
                .toSet()
            val forbiddenDependencies = declaredDependencies - allowedDependencies
            if (forbiddenDependencies.isNotEmpty()) {
                violations += "$modulePath -> ${forbiddenDependencies.sorted().joinToString()}"
            }
        }

        if (violations.isNotEmpty()) {
            throw GradleException(
                "Orchestrator dependency rules violated:\n${violations.joinToString("\n")}",
            )
        }
    }
}

tasks.register("orchestratorCheck") {
    group = "verification"
    description = "Runs all Orchestrator module tests and dependency checks."
    dependsOn(
        ":orchestrator:api:test",
        ":orchestrator:core:test",
        ":orchestrator:runtime:test",
        ":orchestrator:testing:test",
        checkOrchestratorDependencies,
    )
}
