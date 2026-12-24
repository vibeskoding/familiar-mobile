package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.data.store.harness.StoreMigrations
import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.OpenStore
import com.vibeskoding.familiar.app.data.store.support.TestStore
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** The explicit reset after a downgrade: the file of a newer build becomes an empty current one, or stays as it was. */
class StoreDowngradeTest {
    @TempDir
    lateinit var directory: Path

    /** Everything SQLite stores about the schema: tables, indexes, views and triggers. */
    private fun schema(store: OpenStore) = TestStore.rows(
        store.driver,
        "SELECT type, name, sql FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' ORDER BY type, name",
        3,
    )

    /** What a newer build may add: a table whose key has no cascade, a view, an index, a trigger and a version. */
    private fun makeItNewer(store: OpenStore) = listOf(
        "CREATE TABLE newer_parent (id INTEGER PRIMARY KEY)",
        "CREATE TABLE newer_child (id INTEGER PRIMARY KEY, parent_id INTEGER NOT NULL REFERENCES newer_parent (id))",
        "INSERT INTO newer_parent VALUES (1)",
        "INSERT INTO newer_child VALUES (1, 1)",
        "CREATE INDEX newer_child_parent ON newer_child (parent_id)",
        "CREATE VIEW newer_view AS SELECT id FROM newer_parent",
        "CREATE TRIGGER newer_trigger AFTER INSERT ON newer_parent BEGIN SELECT 1; END",
        "PRAGMA user_version = 99",
    ).forEach { TestStore.execute(store.driver, it) }

    @Test
    fun aFileOfANewerBuildBecomesAnEmptyCurrentOne() {
        val expected = TestStore.inMemory().use { schema(it) }
        TestStore.file(directory.resolve("store.db")).use { store ->
            StoreMigrations.caseFor(1).seed.forEach { TestStore.execute(store.driver, it) }
            makeItNewer(store)
            StoreDowngrade.reset(store.driver)
            assertEquals(expected, schema(store))
            listOf("computer", "approval_log", "bookmark", "session_cache", "host_key").forEach {
                assertEquals(0L, TestStore.scalar(store.driver, "SELECT count(*) FROM $it"), it)
            }
            assertEquals(FamiliarDatabase.Schema.version.toString(), TestStore.pragma(store.driver, "user_version"))
            assertEquals("ok", TestStore.pragma(store.driver, "integrity_check"))
            assertEquals("1", TestStore.pragma(store.driver, "foreign_keys"))
        }
    }

    @Test
    fun withoutDeferredForeignKeysDroppingTheNewerParentWouldFailSoTheScenarioIsReal() {
        TestStore.file(directory.resolve("control.db")).use { store ->
            makeItNewer(store)
            assertFailsWith<SQLException> { TestStore.execute(store.driver, "DROP TABLE newer_parent") }
        }
    }

    @Test
    fun aResetThatFailsHalfwayChangesNothingAndKeepsTheNewerVersion() {
        TestStore.file(directory.resolve("store.db")).use { store ->
            StoreMigrations.caseFor(1).seed.forEach { TestStore.execute(store.driver, it) }
            makeItNewer(store)
            val before = schema(store)
            val rowsBefore = TestStore.scalar(store.driver, "SELECT count(*) FROM computer")
            assertFailsWith<IllegalStateException> {
                StoreDowngrade.reset(store.driver, createSchema = { error("the schema cannot be created") })
            }
            assertEquals(before, schema(store))
            assertEquals(rowsBefore, TestStore.scalar(store.driver, "SELECT count(*) FROM computer"))
            assertEquals("99", TestStore.pragma(store.driver, "user_version"))
            assertEquals(
                StoreOpenResult.StoreDowngradeDetected(99, FamiliarDatabase.Schema.version),
                StoreVersionGuard.check(99, FamiliarDatabase.Schema.version),
            )
        }
    }

    @Test
    fun idsStartAgainAfterTheReset() {
        TestStore.file(directory.resolve("store.db")).use { store ->
            StoreMigrations.caseFor(1).seed.forEach { TestStore.execute(store.driver, it) }
            StoreDowngrade.reset(store.driver)
            assertEquals(1L, Fixtures.computer(store.database))
        }
    }

    @Test
    fun anEmptyDatabaseResetsToo() {
        TestStore.file(directory.resolve("empty.db")).use { store ->
            StoreDowngrade.reset(store.driver)
            val tables = "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'"
            assertEquals(TABLE_COUNT, TestStore.scalar(store.driver, tables))
        }
    }

    @Test
    fun theVersionGuardFlagsOnlyAFileNewerThanTheApp() {
        val app = FamiliarDatabase.Schema.version
        assertEquals(StoreOpenResult.StoreDowngradeDetected(app + 1, app), StoreVersionGuard.check(app + 1, app))
        assertEquals(StoreOpenResult.StoreDowngradeDetected(99, app), StoreVersionGuard.check(99, app))
        assertNull(StoreVersionGuard.check(app, app))
        assertNull(StoreVersionGuard.check(app - 1, app))
        assertNull(StoreVersionGuard.check(0, app))
    }

    private companion object {
        const val TABLE_COUNT = 10L
    }
}
