import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

/**
 * Compose stability gate (TE-119): `composeStabilityCheck` reads the Compose compiler reports of the release build and
 * fails on an unstable parameter of a screen-level composable (a function whose name ends with `Screen`).
 */
// One report directory per compile task: the debug and release compilations run in parallel and must not overwrite each
// other, and declaring the directory as an output keeps the build cache and up-to-date checks correct.
tasks.withType<KotlinCompile>().configureEach {
    val reports = layout.buildDirectory.dir("compose_compiler/$name")
    outputs.dir(reports)
    compilerOptions.freeCompilerArgs.addAll(
        reports.map { listOf("-P", "plugin:androidx.compose.compiler.plugins.kotlin:reportsDestination=${it.asFile.absolutePath}") },
    )
}

val stabilityCheck = tasks.register<ComposeStabilityCheck>("composeStabilityCheck") {
    group = "verification"
    description = "Fails on an unstable parameter of a screen-level composable (TE-119)."
    reportsDirectory.set(layout.buildDirectory.dir("compose_compiler"))
    screenSuffix.set("Screen")
}

// The reports are written by the Kotlin compile tasks; run the gate after them, for every variant that compiled.
stabilityCheck.configure {
    dependsOn(tasks.matching { it.name.startsWith("compile") && it.name.endsWith("Kotlin") })
}

tasks.matching { it.name == "check" }.configureEach {
    dependsOn(stabilityCheck)
}
