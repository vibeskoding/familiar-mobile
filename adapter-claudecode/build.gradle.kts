plugins {
    id("familiar.kmp-library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.sharedCore)
            api(projects.sharedHost)
            implementation(libs.kotlinx.serialization.json)
        }
    }
}

// The Kotlin half of the conformance corpus (TE-08) reads `conformance/` from the project; the folder is an input, so
// a change to a case or fixture reruns the tests, and its location reaches the test as a system property.
tasks.named<Test>("jvmTest") {
    val corpus = rootProject.layout.projectDirectory.dir("conformance")
    inputs.dir(corpus.dir("cases")).withPropertyName("conformanceCases").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(corpus.dir("fixtures")).withPropertyName("conformanceFixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file(corpus.file("MANIFEST.json")).withPropertyName("conformanceManifest").withPathSensitivity(PathSensitivity.RELATIVE)
    doFirst { systemProperty("familiar.conformance.dir", corpus.asFile.path) }
}
