import com.android.build.api.dsl.LibraryExtension

/**
 * Convention for a feature module (docs/build/parallel-plan.md). A feature depends on the shared ports, the design
 * system and `feature-api`, never on another feature. Its resources start with the module's own prefix
 * (`feature-chat` -> `chat_`), so no two features can define the same one.
 *
 * Tests: JUnit 5 for plain tests; Compose screens run on the JVM with Robolectric, which needs the JUnit 4 rule and so
 * the vintage engine. Robolectric would download its Android runtime itself while a test runs; here Gradle resolves it,
 * so its checksum is verified and no test uses the network.
 */
plugins {
    id("familiar.android-library")
}

val libs = the<VersionCatalogsExtension>().named("libs")

fun library(alias: String) = libs.findLibrary(alias).get()

val feature = project.name.removePrefix("feature-")

extensions.configure<LibraryExtension> {
    namespace = "com.vibeskoding.familiar.app.$feature"
    resourcePrefix = "${feature}_"
    testOptions.unitTests.isIncludeAndroidResources = true
}

val robolectricAndroid = configurations.create("robolectricAndroid") {
    isCanBeConsumed = false
    isTransitive = false
}

/** Points Robolectric at the folder of the runtime jar in the Gradle cache. Resolved only when a test runs. */
class RobolectricRuntime(@get:Classpath val runtime: FileCollection) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> =
        listOf("-Drobolectric.offline=true", "-Drobolectric.dependency.dir=${runtime.singleFile.parent}")
}

dependencies {
    "robolectricAndroid"(library("robolectric-android"))
    "implementation"(project(":shared-core"))
    "implementation"(project(":shared-host"))
    "implementation"(project(":ui-system"))
    "implementation"(library("kotlinx-coroutines-android"))
    "implementation"(library("androidx-lifecycle-viewmodel-compose"))
    "implementation"(library("androidx-lifecycle-runtime-compose"))
    "implementation"(library("androidx-activity-compose"))

    "testImplementation"(project(":shared-fakes"))
    "testImplementation"(library("kotlin-test"))
    "testImplementation"(library("kotlin-test-junit5"))
    "testImplementation"(library("kotlinx-coroutines-test"))
    "testImplementation"(library("junit4"))
    "testImplementation"(library("robolectric"))
    "testImplementation"(platform(library("compose-bom")))
    "testImplementation"(library("compose-ui-test-junit4"))
    "testImplementation"(library("androidx-test-ext-junit"))
    "debugImplementation"(platform(library("compose-bom")))
    "debugImplementation"(library("compose-ui-test-manifest"))
    "testRuntimeOnly"(platform(library("junit-bom")))
    "testRuntimeOnly"(library("junit-platform-launcher"))
    "testRuntimeOnly"(library("junit-vintage-engine"))
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // One test process per module: up to four builds share this machine.
    maxParallelForks = 1
    jvmArgumentProviders.add(RobolectricRuntime(robolectricAndroid))
}
