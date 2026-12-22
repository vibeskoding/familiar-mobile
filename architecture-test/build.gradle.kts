plugins {
    id("familiar.jvm-tests")
}

dependencies {
    testImplementation(libs.konsist)
}

tasks.test {
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    // The tests read the sources of every module, so they run again whenever any of them (or a seeded violation) changes.
    inputs.files(rootProject.fileTree("gate-seeds"))
    rootProject.subprojects.filter { it != project }.forEach { module -> inputs.files(module.fileTree("src")) }
    systemProperty("familiar.projectRoot", rootProject.projectDir.absolutePath)
    // Every other Gradle module is read by the rules, so a new module cannot be left out of them by accident.
    systemProperty("familiar.modules", rootProject.subprojects.map { it.name }.filter { it != project.name }.joinToString(","))
    providers.gradleProperty("seedViolation").orNull?.let { systemProperty("familiar.seed", it) }
}
