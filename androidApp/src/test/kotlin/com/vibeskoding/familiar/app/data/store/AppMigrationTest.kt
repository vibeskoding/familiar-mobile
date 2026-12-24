package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.harness.AppMigrationSubject
import com.vibeskoding.familiar.app.data.store.harness.MigrationHarness
import com.vibeskoding.familiar.app.data.store.harness.StoreMigrations
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Gate TE-124 on the real schema: every migration runs on a database built at its previous version, with data. */
class AppMigrationTest {
    @TempDir
    lateinit var directory: Path

    private val harness get() = MigrationHarness(AppMigrationSubject, directory)

    @Test
    fun everyMigrationKeepsTheData() {
        val failures = (1 until AppMigrationSubject.latestVersion).flatMap { harness.run(StoreMigrations.caseFor(it)) }
        assertEquals(emptyList(), failures)
    }

    @Test
    fun everyReleasedVersionHasASchemaSnapshot() {
        val missing = (1 until AppMigrationSubject.latestVersion).filter { AppMigrationSubject.snapshot(it) == null }
        assertEquals(emptyList(), missing, "run generateDebugFamiliarDatabaseSchema and commit <n>.db")
    }

    @Test
    fun theSeedOfEveryVersionFitsItsSnapshotAndCoversEveryTable() {
        (1..AppMigrationSubject.latestVersion).forEach { version ->
            assertNotNull(AppMigrationSubject.snapshot(version), "snapshot $version.db")
            assertEquals(emptyList(), harness.run(StoreMigrations.caseFor(version), to = version))
        }
    }
}
