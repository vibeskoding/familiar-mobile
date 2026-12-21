package com.vibeskoding.familiar.app.data.store.harness

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.app.data.store.support.Fixtures
import com.vibeskoding.familiar.app.data.store.support.TestStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The transaction audit itself: an unwrapped multi-statement write is reported, a wrapped one is not. */
class TransactionAuditTest {
    private val store = TestStore.inMemory()
    private val audit = AuditingSqlDriver(store.driver)
    private val database = FamiliarDatabase(audit)
    private val computerId = Fixtures.computer(store.database)

    @AfterTest
    fun close() = store.close()

    private fun bookmark(key: String) = database.bookmarkQueries.addBookmark(computerId, "s", key, Fixtures.NOW_MS)

    @Test
    fun twoWritesOutsideATransactionAreReported() {
        audit.reset()
        bookmark("a")
        bookmark("b")
        val violations = audit.atomicityViolations()
        assertEquals(2, violations.size)
        assertTrue(violations.all { it.startsWith("write outside a transaction: INSERT INTO bookmark") })
    }

    @Test
    fun twoWritesInOneTransactionPass() {
        audit.reset()
        database.transaction {
            bookmark("a")
            bookmark("b")
        }
        assertEquals(emptyList(), audit.atomicityViolations())
    }

    @Test
    fun nestedTransactionsCountAsOne() {
        audit.reset()
        database.transaction {
            bookmark("a")
            database.transaction { bookmark("b") }
        }
        assertEquals(emptyList(), audit.atomicityViolations())
    }

    @Test
    fun writesSplitOverTwoTransactionsAreReported() {
        audit.reset()
        database.transaction { bookmark("a") }
        database.transaction { bookmark("b") }
        assertEquals(listOf("2 writes split over 2 transactions"), audit.atomicityViolations())
    }

    @Test
    fun oneWriteNeedsNoTransactionAndReadsAreIgnored() {
        audit.reset()
        bookmark("a")
        database.bookmarkQueries.isBookmarked(computerId, "s", "a").executeAsOneOrNull()
        assertEquals(emptyList(), audit.atomicityViolations())
        assertEquals(2, audit.statements.size)
    }

    @Test
    fun resetForgetsEarlierStatements() {
        bookmark("a")
        bookmark("b")
        audit.reset()
        assertEquals(emptyList(), audit.statements)
        assertEquals(emptyList(), audit.atomicityViolations())
    }
}
