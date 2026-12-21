package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.harness.StoreMigrations
import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.OpenStore
import com.vibeskoding.familiar.app.data.store.support.TestStore
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals

/** A downgrade must not crash the start-up: the file is emptied and created again at this build's version. */
class StoreDowngradeTest {
    @TempDir
    lateinit var directory: Path

    private fun schema(store: OpenStore) = TestStore.rows(
        store.driver,
        "SELECT type, name, sql FROM sqlite_master WHERE name NOT LIKE 'sqlite_%' ORDER BY name",
        3,
    )

    @Test
    fun aFilledDatabaseFromAnotherVersionBecomesAnEmptyCurrentOne() {
        val expected = TestStore.inMemory().use { schema(it) }
        TestStore.file(directory.resolve("store.db")).use { store ->
            StoreMigrations.caseFor(1).seed.forEach { TestStore.execute(store.driver, it) }
            TestStore.execute(store.driver, "CREATE TABLE table_of_a_newer_build (x INTEGER)")
            TestStore.execute(store.driver, "PRAGMA user_version = 99")
            StoreDowngrade.reset(store.driver)
            assertEquals(expected, schema(store))
            listOf("computer", "approval_log", "bookmark", "session_cache", "host_key").forEach {
                assertEquals(0L, TestStore.scalar(store.driver, "SELECT count(*) FROM $it"), it)
            }
            assertEquals("ok", TestStore.pragma(store.driver, "integrity_check"))
            assertEquals("1", TestStore.pragma(store.driver, "foreign_keys"))
        }
    }

    @Test
    fun idsStartAgainAfterTheReset() {
        TestStore.file(directory.resolve("store.db")).use { store ->
            StoreMigrations.caseFor(1).seed.forEach { TestStore.execute(store.driver, it) }
            StoreDowngrade.reset(store.driver)
            val id = Fixtures.computer(store.database)
            assertEquals(1L, id)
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

    private companion object {
        const val TABLE_COUNT = 9L
    }
}
