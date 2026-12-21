/**
 * Whole-repository gates, applied to the root project only:
 *  - `cpdCheck`: no duplicated code of more than 50 tokens across all production sources (TE-119; PMD CPD);
 *  - the root `check` runs `cpdCheck` and the architecture test, so `./gradlew build` runs every gate once.
 */
plugins {
    base
}

val libs = the<VersionCatalogsExtension>().named("libs")

val cpd = configurations.create("cpd") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    cpd(libs.findLibrary("pmd-cli").get())
    cpd(libs.findLibrary("pmd-kotlin").get())
}

/** Longest duplicate that is allowed, in tokens: a duplicate must be shorter than this (TE-119). */
val minimumDuplicateTokens = 50

/** Production source directories of every module; test source sets are exempt. Computed at execution time. */
fun productionSourceDirectories(): List<File> {
    val modules = subprojects.filter { it.name != "architecture-test" }
    val regular = modules.flatMap { module ->
        module.layout.projectDirectory.dir("src").asFile.listFiles { dir ->
            dir.isDirectory && !dir.name.endsWith("Test") && dir.name != "test"
        }.orEmpty().toList()
    }
    val seeded = providers.gradleProperty("seedViolation").orNull?.let { seed ->
        modules.map { rootProject.layout.projectDirectory.dir("gate-seeds/$seed/${it.name}").asFile }.filter { it.isDirectory }
    }.orEmpty()
    return regular + seeded
}

val cpdCheck = tasks.register<JavaExec>("cpdCheck") {
    group = "verification"
    description = "Fails on duplicated Kotlin code of $minimumDuplicateTokens tokens or more (TE-119)."
    classpath = cpd
    mainClass.set("net.sourceforge.pmd.cli.PmdCli")
    doFirst {
        val directories = productionSourceDirectories().flatMap { listOf("--dir", it.absolutePath) }
        args(listOf("cpd", "--language", "kotlin", "--minimum-tokens", "$minimumDuplicateTokens") + directories)
    }
    inputs.files(provider { productionSourceDirectories().map { fileTree(it) } })
    outputs.upToDateWhen { false }
}

tasks.named("check") {
    dependsOn(cpdCheck)
    dependsOn(":architecture-test:test")
}
