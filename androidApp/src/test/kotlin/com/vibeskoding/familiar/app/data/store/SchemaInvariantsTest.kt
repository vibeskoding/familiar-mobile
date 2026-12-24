package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.support.TestStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Properties of the whole schema that the engineering standard asks for (CLAUDE.md section 5), read from SQLite. */
class SchemaInvariantsTest {
    private val store = TestStore.inMemory()
    private val driver: SqlDriver = store.driver

    @AfterTest
    fun close() = store.close()

    private fun tables(): List<String> = TestStore.rows(
        driver,
        "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name",
        1,
    ).map { requireNotNull(it.single()) }

    /** `PRAGMA table_info`: name, declared type and primary-key position of each column. */
    private fun columns(table: String): List<Triple<String, String, Int>> =
        TestStore.rows(driver, "PRAGMA table_info($table)", 6).map {
            Triple(
                requireNotNull(it[1]),
                requireNotNull(it[2]),
                requireNotNull(it[5]).toInt(),
            )
        }

    private fun indexColumns(table: String): List<List<String>> {
        val indexes = TestStore.rows(driver, "PRAGMA index_list($table)", 5).map { requireNotNull(it[1]) }
        val declared = indexes.map { index ->
            TestStore.rows(driver, "PRAGMA index_info($index)", 3).map { requireNotNull(it[2]) }
        }
        val primaryKey = columns(table).filter { it.third > 0 }.sortedBy { it.third }.map { it.first }
        return declared + listOf(primaryKey)
    }

    @Test
    fun theSchemaHoldsTheTablesOfThePlan() {
        assertEquals(
            listOf(
                "approval_log", "bookmark", "computer", "event_offset", "host_event", "host_key", "notification_log",
                "phone_state", "session_cache", "transcript_offset",
            ),
            tables(),
        )
    }

    @Test
    fun everyTableHasAPrimaryKey() {
        assertEquals(emptyList(), tables().filter { table -> columns(table).none { it.third > 0 } })
    }

    @Test
    fun everyForeignKeyPointsAtAComputerAndIsServedByAnIndex() {
        val unserved = mutableListOf<String>()
        tables().forEach { table ->
            val keys = TestStore.rows(driver, "PRAGMA foreign_key_list($table)", 8).groupBy { it[0] }
            keys.values.forEach { parts ->
                assertEquals("computer", parts.first()[2], "$table references only computer")
                assertEquals("CASCADE", parts.first()[6], "$table removes its rows with the computer")
                val local = parts.sortedBy { it[1]?.toInt() }.map { requireNotNull(it[3]) }
                if (indexColumns(table).none { it.take(local.size) == local }) unserved += "$table$local"
            }
        }
        assertEquals(
            emptyList(),
            unserved,
            "a foreign key without an index makes every delete of a computer scan the table",
        )
    }

    @Test
    fun everyTableOfAComputerReferencesIt() {
        val aboutThePhone = setOf("computer", "phone_state")
        val withoutKey = tables().filter { it !in aboutThePhone }.filter {
            TestStore.rows(driver, "PRAGMA foreign_key_list($it)", 8).isEmpty()
        }
        assertEquals(emptyList(), withoutKey)
    }

    @Test
    fun noColumnCanHoldASecretOrMessageText() {
        val offending = tables().flatMap { table ->
            columns(table).map { it.first }.filter(::mayHoldSecretOrText).map { "$table.$it" }
        }
        assertEquals(emptyList(), offending)
    }

    private fun mayHoldSecretOrText(column: String): Boolean =
        column !in ALLOWED_COLUMNS && column.split('_').any { it in FORBIDDEN_WORDS }

    @Test
    fun onlyTheKnownColumnsAreBinary() {
        val binary = tables().flatMap { table ->
            columns(table).filter { it.second == "BLOB" }.map { "$table.${it.first}" }
        }
        assertEquals(
            listOf("host_key.public_key", "approval_log.input_hash", "transcript_offset.head_fingerprint").sorted(),
            binary.sorted(),
        )
    }

    @Test
    fun everyColumnHasADeclaredType() {
        val untyped = tables().flatMap { table ->
            columns(table).filter { it.second.isBlank() }.map { "$table.${it.first}" }
        }
        assertEquals(emptyList(), untyped)
    }

    @Test
    fun everyIdColumnThatGrowsNeverReusesAValue() {
        val sql = TestStore.rows(driver, "SELECT name, sql FROM sqlite_master WHERE type = 'table'", 2)
        val growing = sql.filter { (_, ddl) ->
            requireNotNull(ddl).contains(
                "INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT",
            )
        }.map { it[0] }
        assertTrue(
            growing.containsAll(listOf("computer", "approval_log", "bookmark", "notification_log")),
            "found $growing",
        )
    }

    private companion object {
        /** A column named after one of these words could hold a secret or the text of a message (SR-44, DEC-11). */
        val FORBIDDEN_WORDS = setOf(
            "password", "passphrase", "secret", "token", "private", "credential", "body", "content", "prompt",
            "text", "message", "input",
        )

        /** Named like a forbidden word but fine: a hash of the input, and the key of a message. */
        val ALLOWED_COLUMNS = setOf("input_hash", "message_key")
    }
}
