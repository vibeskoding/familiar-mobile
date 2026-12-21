plugins {
    id("familiar.android-app")
    id("app.cash.sqldelight")
}

/** The local store (TE-06): SQL in `src/main/sqldelight`, the generated database and queries in the data layer. */
sqldelight {
    databases {
        create("FamiliarDatabase") {
            packageName.set("com.vibeskoding.familiar.app.data.store.db")
            // The SQLite dialect follows minSdk (33 -> SQLite 3.32), so a statement the oldest device cannot run fails the build.
            // One `<n>.db` per released schema version (outside the SQL sources, which the generator reads): the task
            // `verifySqlDelightMigration` migrates each to the latest schema.
            schemaOutputDirectory.set(layout.projectDirectory.dir("schemas"))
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

    buildTypes {
        release {
            // Code and resource shrinking, obfuscation and optimisation (R8, AGP 9.3+ DSL). The release artifact is
            // unsigned: CI builds it and the owner signs offline (DEC-21).
            optimization {
                enable = true
            }
        }
    }
}

dependencies {
    implementation(projects.sharedCore)
    implementation(projects.sharedHost)
    implementation(projects.adapterClaudecode)
    implementation(projects.uiSystem)
    implementation(libs.androidx.activity.compose)
    // Installs the baseline profile (src/main/baseline-prof.txt) at first run on devices that need it.
    implementation(libs.androidx.profileinstaller)

    implementation(libs.sqldelight.android.driver)

    debugImplementation(libs.leakcanary.android)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.sqldelight.sqlite.driver)
    testRuntimeOnly(platform(libs.junit.bom))
    testRuntimeOnly(libs.junit.platform.launcher)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.leakcanary.android.instrumentation)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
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
    val schemaDirectory = layout.projectDirectory.dir("schemas").asFile
    sqlDirectories.forEach { inputs.dir(it) }
    inputs.files(fileTree(schemaDirectory))
    systemProperty("familiar.store.sqlDirs", sqlDirectories.joinToString(File.pathSeparator) { it.absolutePath })
    systemProperty("familiar.store.schemaDir", schemaDirectory.absolutePath)
}
