package com.vibeskoding.familiar.app.data.store.harness

import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.support.TestStore

/**
 * The column sets that identify one row of each table: the primary key, every unique index, and `rowid` (which is
 * how SQLite prints a lookup on an `INTEGER PRIMARY KEY`). A lookup that fixes all columns of one of them returns at
 * most one row.
 */
internal class UniqueKeys(private val byTable: Map<String, List<Set<String>>>) {
    /** True when fixing [columns] of [table] selects at most one row. */
    fun identifiesOneRow(table: String, columns: Set<String>): Boolean =
        byTable[table].orEmpty().any { key -> columns.containsAll(key) }

    companion object {
        const val ROWID: String = "rowid"

        val NONE = UniqueKeys(emptyMap())

        /** Reads the keys of every table through `PRAGMA`; O(tables + indexes). */
        fun read(driver: SqlDriver): UniqueKeys {
            val tables = TestStore.rows(
                driver,
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'",
                1,
            ).map { requireNotNull(it.single()) }
            return UniqueKeys(tables.associateWith { table -> keysOf(driver, table) })
        }

        private fun keysOf(driver: SqlDriver, table: String): List<Set<String>> {
            val primary = TestStore.rows(driver, "PRAGMA table_info($table)", 6)
                .filter { requireNotNull(it[5]).toInt() > 0 }
                .map { requireNotNull(it[1]) }
            val unique = TestStore.rows(driver, "PRAGMA index_list($table)", 5)
                .filter { requireNotNull(it[2]) == "1" }
                .map { index -> indexColumns(driver, requireNotNull(index[1])) }
            return listOf(setOf(ROWID), primary.toSet()).filter { it.isNotEmpty() } + unique
        }

        private fun indexColumns(driver: SqlDriver, index: String): Set<String> =
            TestStore.rows(driver, "PRAGMA index_info($index)", 3).mapNotNull { it[2] }.toSet()
    }
}
