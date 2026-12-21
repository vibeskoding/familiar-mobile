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
    providers.gradleProperty("seedViolation").orNull?.let { systemProperty("familiar.seed", it) }
}
