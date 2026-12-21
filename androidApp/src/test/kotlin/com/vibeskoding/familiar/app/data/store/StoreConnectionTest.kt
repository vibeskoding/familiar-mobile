package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.data.store.support.TestStore
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** The connection policy of the store (TE-06): foreign keys are on and the journal is write-ahead. */
class StoreConnectionTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun foreignKeysAreEnforced() {
        TestStore.inMemory().use { store ->
            assertEquals("1", TestStore.pragma(store.driver, "foreign_keys"))
        }
    }

    @Test
    fun aConnectionWithoutThePolicyHasForeignKeysOffSoTheAssertionMeansSomething() {
        TestStore.withoutPolicy().use { store ->
            assertEquals("0", TestStore.pragma(store.driver, "foreign_keys"))
        }
    }

    @Test
    fun aRowWithoutItsParentIsRejected() {
        TestStore.inMemory().use { store ->
            assertFailsWith<SQLException> {
                store.database.bookmarkQueries.addBookmark(
                    computerId = 404L,
                    sessionId = "s",
                    messageKey = "m",
                    createdAtMs = 0L,
                )
            }
        }
    }

    @Test
    fun theSameRowIsAcceptedWhenForeignKeysAreOffWhichIsWhyTheyAreAsserted() {
        TestStore.withoutPolicy().use { store ->
            store.database.bookmarkQueries.addBookmark(
                computerId = 404L,
                sessionId = "s",
                messageKey = "m",
                createdAtMs = 0L,
            )
            assertEquals(1L, TestStore.scalar(store.driver, "SELECT count(*) FROM bookmark"))
            assertEquals(1L, TestStore.rows(store.driver, "PRAGMA foreign_key_check", 4).size.toLong())
        }
    }

    @Test
    fun theJournalOfAFileDatabaseIsWriteAheadAndStaysSoAfterReopening() {
        val path = directory.resolve("store.db")
        TestStore.file(path).use { assertEquals("wal", TestStore.pragma(it.driver, "journal_mode")) }
        TestStore.file(path).use { assertEquals("wal", TestStore.pragma(it.driver, "journal_mode")) }
    }

    @Test
    fun aTemporaryDatabaseDoesNotUseWriteAheadLoggingSoItIsNotUsedToTestTheJournal() {
        TestStore.inMemory().use { assertNotEquals("wal", TestStore.pragma(it.driver, "journal_mode")) }
    }

    @Test
    fun aNewDatabaseCarriesTheSchemaVersionAndIsConsistent() {
        TestStore.inMemory().use { store ->
            assertEquals(FamiliarDatabase.Schema.version.toString(), TestStore.pragma(store.driver, "user_version"))
            assertEquals("ok", TestStore.pragma(store.driver, "integrity_check"))
            assertEquals(emptyList(), TestStore.rows(store.driver, "PRAGMA foreign_key_check", 4))
        }
    }
}
