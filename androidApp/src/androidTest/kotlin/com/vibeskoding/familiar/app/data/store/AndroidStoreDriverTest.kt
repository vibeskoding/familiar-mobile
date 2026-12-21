package com.vibeskoding.familiar.app.data.store

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The production connection policy on a real SQLite (TE-06): foreign keys on and write-ahead logging. Runs on an
 * emulator or device in the instrumented job; the JVM tests cover the same policy through `sqlite-jdbc`.
 */
@RunWith(AndroidJUnit4::class)
class AndroidStoreDriverTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "store-policy-test.db"

    @After
    fun deleteDatabase() {
        context.deleteDatabase(name)
    }

    private fun pragma(driver: SqlDriver, pragma: String): String = driver.executeQuery(
        identifier = null,
        sql = "PRAGMA $pragma",
        mapper = { cursor ->
            check(cursor.next().value) { "PRAGMA $pragma returned no row" }
            QueryResult.Value(requireNotNull(cursor.getString(0)))
        },
        parameters = 0,
    ).value

    @Test
    fun foreignKeysAreOnAndTheJournalIsWriteAhead() {
        AndroidStoreDriver.open(context, name).use { driver ->
            assertEquals("1", pragma(driver, "foreign_keys"))
            assertEquals("wal", pragma(driver, "journal_mode"))
        }
    }
}
