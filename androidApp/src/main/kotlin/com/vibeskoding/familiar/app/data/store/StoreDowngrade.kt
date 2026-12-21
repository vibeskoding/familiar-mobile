package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/**
 * The explicit "Reset local data" after a downgrade was detected ([StoreOpenResult.StoreDowngradeDetected]). It runs
 * only when the owner chose it: **everything in the file is lost**, including computers, pinned host keys (every
 * computer is trusted on first use again) and the approval history. The SSH key lives in the Android Keystore and
 * stays.
 *
 * One transaction: foreign keys are deferred (`PRAGMA defer_foreign_keys`, which works inside a transaction), so a
 * child table of the newer schema without `ON DELETE CASCADE` cannot block the drops; then every trigger, view, index
 * and table of the newer schema is dropped, the current schema is created ([createSchema], a parameter so a test can
 * make that step fail) and `user_version` is set to it. If any step fails the transaction rolls back and the file stays
 * as it was; on Android it runs inside the open helper's `onDowngrade`, so the version stamp rolls back with it.
 */
internal object StoreDowngrade {
    private const val QUOTE = "\u0022"
    private val dropOrder = listOf("trigger", "view", "index", "table")

    fun reset(driver: SqlDriver, createSchema: (SqlDriver) -> Unit = { FamiliarDatabase.Schema.create(it) }) {
        object : TransacterImpl(driver) {}.transaction {
            driver.execute(null, "PRAGMA defer_foreign_keys = ON", 0)
            schemaObjects(driver).forEach { (type, name) ->
                driver.execute(null, "DROP $type IF EXISTS ${quoted(name)}", 0)
            }
            createSchema(driver)
            driver.execute(null, "PRAGMA user_version = ${FamiliarDatabase.Schema.version}", 0)
        }
    }

    /** [name] as a SQL identifier: in double quotes, with a double quote inside doubled. */
    private fun quoted(name: String): String = QUOTE + name.replace(QUOTE, QUOTE + QUOTE) + QUOTE

    /** The type and name of every object SQLite lets us drop (no `sqlite_` internals, no automatic indexes). */
    private fun schemaObjects(driver: SqlDriver): List<Pair<String, String>> = driver.executeQuery(
        identifier = null,
        sql = "SELECT type, name FROM sqlite_master " +
            "WHERE type IN ('trigger', 'view', 'index', 'table') AND name NOT LIKE 'sqlite_%' AND sql IS NOT NULL",
        mapper = { cursor ->
            val objects = mutableListOf<Pair<String, String>>()
            while (cursor.next().value) {
                objects += requireNotNull(cursor.getString(0)) to requireNotNull(cursor.getString(1))
            }
            QueryResult.Value(objects.sortedBy { dropOrder.indexOf(it.first) })
        },
        parameters = 0,
    ).value
}
