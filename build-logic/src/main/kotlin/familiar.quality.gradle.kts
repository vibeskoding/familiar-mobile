import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

/**
 * Compiler strictness shared by every Kotlin module (TE-119): every compiler warning is an error.
 */
tasks.withType<KotlinCompilationTask<*>>().configureEach {
    compilerOptions {
        allWarningsAsErrors.set(true)
    }
}
