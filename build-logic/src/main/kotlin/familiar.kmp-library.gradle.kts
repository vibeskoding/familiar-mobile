import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/**
 * Convention for every Kotlin Multiplatform module that holds shared code (shared-core, shared-host, adapter-claudecode).
 *
 * Targets: `jvm` runs the common tests and is what the Android app consumes; the two iOS targets keep commonMain free
 * of JVM and Android APIs, because the common metadata compilation (which runs on every host) rejects `java.*`.
 */
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("familiar.quality")
}

val libs = the<VersionCatalogsExtension>().named("libs")

kotlin {
    explicitApi()
    jvmToolchain(21)

    jvm {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonTest.dependencies {
            implementation(libs.findLibrary("kotlin-test").get())
            implementation(libs.findLibrary("kotlinx-coroutines-test").get())
        }
        jvmTest.dependencies {
            implementation(libs.findLibrary("kotlin-test-junit5").get())
        }
    }
}

// Gate self-test (tools/gates/verify-seeds.sh): `-PseedViolation=<name>` compiles gate-seeds/<name>/<module>/ as extra
// commonMain sources, so a deliberate violation proves that the gate fails the build.
providers.gradleProperty("seedViolation").orNull?.let { seed ->
    val seedDir = rootProject.layout.projectDirectory.dir("gate-seeds/$seed/${project.name}").asFile
    if (seedDir.isDirectory) {
        kotlin.sourceSets.commonMain { kotlin.srcDir(seedDir) }
    }
}

dependencies {
    "jvmTestRuntimeOnly"(platform(libs.findLibrary("junit-bom").get()))
    "jvmTestRuntimeOnly"(libs.findLibrary("junit-platform-launcher").get())
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
