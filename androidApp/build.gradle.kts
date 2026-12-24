plugins {
    id("familiar.android-app")
    id("app.cash.sqldelight")
}

val schemaSnapshots = "src/main/sqldelight/databases"

/** The local store (TE-06): SQL in `src/main/sqldelight`, the generated database and queries in the data layer. */
sqldelight {
    databases {
        create("FamiliarDatabase") {
            packageName.set("com.vibeskoding.familiar.app.data.store.db")
            // The SQLite dialect follows minSdk (33 resolves to the sqlite-3-30 dialect), so a statement that the oldest
            // device cannot run fails the build.
            // The one place of the schema snapshots: one `<n>.db` per released schema version, next to the SQL. The
            // verify task and the store tests both read it from here. `generateDebugFamiliarDatabaseSchema` writes it and
            // must run on its own (the generator reads this folder, so Gradle refuses both tasks in one build).
            schemaOutputDirectory.set(layout.projectDirectory.dir(schemaSnapshots))
            verifyMigrations.set(true)
            // Gate self-test (tools/gates/verify-seeds.sh): a seeded query or migration is generated with the real ones.
            val seeded = providers.gradleProperty("seedViolation").orNull
                ?.let { rootProject.layout.projectDirectory.dir("gate-seeds/$it/${project.name}/sqldelight").asFile }
                ?.takeIf { it.isDirectory }
            srcDirs.setFrom(listOfNotNull(layout.projectDirectory.dir("src/main/sqldelight").asFile, seeded))
        }
    }
}

android {
    namespace = "com.vibeskoding.familiar.app"

    defaultConfig {
        applicationId = "com.vibeskoding.familiar"
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.0.0-m0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    testOptions.unitTests.isIncludeAndroidResources = true

    packaging {
        // Build metadata of the Bouncy Castle and SLF4J jars: duplicate paths that nothing reads on Android.
        resources.excludes += listOf("META-INF/versions/**", "META-INF/DEPENDENCIES")
    }

    buildTypes {
        debug {
            // Builds the accented, longer `en-XA` and the mirrored `ar-XB`, to find cut or fixed texts (US-105.3).
            isPseudoLocalesEnabled = true
        }
        release {
            // Code and resource shrinking, obfuscation and optimisation (R8, AGP 9.3+ DSL). The release artifact is
            // unsigned: CI builds it and the owner signs offline (DEC-21).
            optimization {
                enable = true
            }
        }
    }
}

/** The Android runtime of the screen tests, resolved by Gradle so that its checksum is verified. */
val robolectricAndroid: Configuration by configurations.creating {
    isCanBeConsumed = false
    isTransitive = false
}

/** Points Robolectric at the folder of its runtime in the Gradle cache. Resolved only when a test runs. */
class RobolectricRuntime(@get:Classpath val runtime: FileCollection) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> =
        listOf("-Drobolectric.offline=true", "-Drobolectric.dependency.dir=${runtime.singleFile.parent}")
}

dependencies {
    implementation(projects.sharedCore)
    implementation(projects.sharedHost)
    implementation(projects.adapterClaudecode)
    implementation(projects.uiSystem)
    implementation(projects.featureApi)
    implementation(projects.featureComputers)
    implementation(projects.featureApprovals)
    implementation(projects.featureSessions)
    implementation(projects.featureChat)
    implementation(projects.featureComposer)
    implementation(projects.featureTerminal)
    implementation(projects.featureFiles)
    implementation(projects.featureSettings)
    // Stand-ins for ports that no package has built yet; removed at the end (docs/build/parallel-plan.md, section 6).
    implementation(projects.sharedFakes)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    // Folding features only; the artifact is already on the classpath through Compose.
    implementation(libs.androidx.window)
    implementation(libs.androidx.activity.compose)
    // Installs the baseline profile (src/main/baseline-prof.txt) at first run on devices that need it.
    implementation(libs.androidx.profileinstaller)

    implementation(libs.sqldelight.android.driver)

    implementation(libs.sshj)
    // The full provider: Android's own "BC" provider lacks the algorithms SSH needs.
    implementation(libs.bouncycastle.provider)

    debugImplementation(libs.leakcanary.android)
    // The empty activity that hosts a composable under test.
    debugImplementation(platform(libs.compose.bom))
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.sqldelight.sqlite.driver)
    testImplementation(libs.mina.sshd.core)
    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.ext.junit)
    testRuntimeOnly(libs.junit.vintage.engine)
    robolectricAndroid(libs.robolectric.android)
    testRuntimeOnly(platform(libs.junit.bom))
    testRuntimeOnly(libs.junit.platform.launcher)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.leakcanary.android.instrumentation)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    jvmArgumentProviders.add(RobolectricRuntime(robolectricAndroid))
    // Journeys against `fakehost/` need docker and its images: -PfakeHost runs them.
    if (!providers.gradleProperty("fakeHost").isPresent) filter { excludeTestsMatching("*FakeHostTest") }
    systemProperty("familiar.repository", rootProject.layout.projectDirectory.asFile.path)
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    // The store tests read the SQL sources (query-plan and migration harness), so they run again when those change.
    val sqlDirectories = listOfNotNull(
        layout.projectDirectory.dir("src/main/sqldelight").asFile,
        providers.gradleProperty("seedViolation").orNull
            ?.let { rootProject.layout.projectDirectory.dir("gate-seeds/$it/${project.name}/sqldelight").asFile }
            ?.takeIf { it.isDirectory },
    )
    val schemaDirectory = layout.projectDirectory.dir(schemaSnapshots).asFile
    sqlDirectories.forEach { inputs.dir(it) }
    inputs.files(fileTree(schemaDirectory))
    // LanguagesTest reads the texts of every module.
    val texts = rootProject.childProjects.keys.map { rootProject.layout.projectDirectory.dir("$it/src/main/res") }
    inputs.files(texts).withPropertyName("texts").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("familiar.store.sqlDirs", sqlDirectories.joinToString(File.pathSeparator) { it.absolutePath })
    systemProperty("familiar.store.schemaDir", schemaDirectory.absolutePath)
}

// SQLDelight's verify task reads the `.db` snapshots but does not declare them as inputs, so with the build cache a
// deleted or changed snapshot would come back "FROM-CACHE, green". Declaring them makes it run again.
tasks.matching { it.name.startsWith("verify") && it.name.endsWith("FamiliarDatabaseMigration") }.configureEach {
    inputs.files(fileTree(layout.projectDirectory.dir(schemaSnapshots)) { include("*.db") })
        .withPropertyName("schemaSnapshots")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
