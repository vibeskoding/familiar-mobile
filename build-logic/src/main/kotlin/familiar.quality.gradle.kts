import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/**
 * Static analysis shared by every Kotlin module (TE-119, engineering standard 4):
 *  - every compiler warning is an error;
 *  - detekt (rules, complexity limits, formatting through its ktlint wrapper) runs with zero findings; the
 *    configuration is `config/detekt/detekt.yml`;
 *  - `staticAnalysis` is the module's one entry point: all detekt tasks, with type resolution where the plugin offers it.
 */
plugins {
    id("dev.detekt")
}

val libs = the<VersionCatalogsExtension>().named("libs")

tasks.withType<KotlinCompilationTask<*>>().configureEach {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}

detekt {
    config.setFrom(rootProject.layout.projectDirectory.file("config/detekt/detekt.yml"))
    buildUponDefaultConfig = true
    basePath.set(rootProject.layout.projectDirectory)
    // The clean fixtures of the architecture test are deliberately not compilable packages.
    source.setFrom(fileTree(layout.projectDirectory.dir("src")) { exclude("**/fixtures/**") })
}

dependencies {
    "detektPlugins"(libs.findLibrary("detekt-rules-ktlint-wrapper").get())
}

// Generated code (for example the SQLDelight queries, written to the build directory) is not ours to lint: the
// generator decides its layout, and the SQL it comes from is checked by the store tests instead.
tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    val generated = layout.buildDirectory.dir("generated").get().asFile.toPath()
    exclude { element -> element.file.toPath().startsWith(generated) }
}

// Gate self-test: the seeded violations of tools/gates are analysed together with the module's own sources.
providers.gradleProperty("seedViolation").orNull?.let { seed ->
    val seedDir = rootProject.layout.projectDirectory.dir("gate-seeds/$seed/${project.name}").asFile
    if (seedDir.isDirectory) {
        detekt.source.from(seedDir)
    }
}

val staticAnalysis = tasks.register("staticAnalysis") {
    group = "verification"
    description = "Runs every detekt task of this module (TE-119)."
    dependsOn(
        tasks.matching { task ->
            task.name.startsWith("detekt") &&
                !task.name.endsWith("SourceSet") &&
                task.name != "detektGenerateConfig" &&
                !task.name.startsWith("detektBaseline")
        },
    )
}

// `./gradlew check` and therefore `build` run the static analysis of every module.
tasks.matching { it.name == "check" }.configureEach {
    dependsOn(staticAnalysis)
}
