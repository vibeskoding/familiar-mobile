package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/**
 * What to do when an older build opens a database that a newer build made (a sideloaded downgrade): SQLite cannot know
 * the newer schema, so the file is emptied and created again at this build's version instead of crashing at start-up
 * (US-018.3). **Everything in the file is lost**, including computers and pinned host keys; the SSH key itself lives in
 * the Android Keystore and survives. See dec-0003 for the open question to the owner.
 */
internal object StoreDowngrade {
    fun reset(driver: SqlDriver) {
        tableNames(driver).forEach { name -> driver.execute(null, "DROP TABLE IF EXISTS \"$name\"", 0) }
        FamiliarDatabase.Schema.create(driver)
    }

    private fun tableNames(driver: SqlDriver): List<String> = driver.executeQuery(
        identifier = null,
        sql = "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'",
        mapper = { cursor ->
            val names = mutableListOf<String>()
            while (cursor.next().value) {
                names += requireNotNull(cursor.getString(0))
            }
            QueryResult.Value(names.toList())
        },
        parameters = 0,
    ).value
}
