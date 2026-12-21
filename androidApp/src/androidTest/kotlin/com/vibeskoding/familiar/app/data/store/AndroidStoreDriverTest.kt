package com.vibeskoding.familiar.app.data.store

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The production connection policy and the downgrade handling on a real SQLite (TE-06). Runs on an emulator or device
 * in the instrumented job; the JVM tests cover the same policy through `sqlite-jdbc`.
 */
@RunWith(AndroidJUnit4::class)
class AndroidStoreDriverTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "store-policy-test.db"
    private val newerVersion = 99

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

    private fun opened(): SqlDriver = (AndroidStoreDriver.open(context, name) as StoreOpenResult.Opened).driver

    @Test
    fun foreignKeysAreOnAndTheJournalIsWriteAhead() {
        opened().use { driver ->
            assertEquals("1", pragma(driver, "foreign_keys"))
            assertEquals("wal", pragma(driver, "journal_mode"))
        }
    }

    private fun createFileOfANewerBuild(): File {
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null).use { db ->
            db.execSQL("CREATE TABLE newer_only (id INTEGER PRIMARY KEY)")
            db.version = newerVersion
        }
        return context.getDatabasePath(name)
    }

    @Test
    fun aFileOfANewerBuildIsReportedAndLeftUntouched() {
        val file = createFileOfANewerBuild()
        val before = file.readBytes()
        val result = AndroidStoreDriver.open(context, name)
        assertEquals(
            StoreOpenResult.StoreDowngradeDetected(newerVersion.toLong(), FamiliarDatabase.Schema.version),
            result,
        )
        assertArrayEquals(before, file.readBytes())
    }

    @Test
    fun aCorruptFileDoesNotCrashTheStartAndBecomesANewStore() {
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(CORRUPT_FILE_BYTES) { CORRUPT_BYTE })
        opened().use { driver ->
            assertEquals(FamiliarDatabase.Schema.version.toString(), pragma(driver, "user_version"))
            assertEquals("ok", pragma(driver, "integrity_check"))
        }
    }

    @Test
    fun theExplicitResetMakesItACurrentEmptyStore() {
        createFileOfANewerBuild()
        AndroidStoreDriver.reset(context, name)
        opened().use { driver ->
            assertEquals(FamiliarDatabase.Schema.version.toString(), pragma(driver, "user_version"))
            assertTrue(pragma(driver, "foreign_keys") == "1")
        }
    }

    private companion object {
        /** Eight KiB of one byte value: not a SQLite header, so opening it reports a corrupt database. */
        const val CORRUPT_FILE_BYTES = 8192
        const val CORRUPT_BYTE: Byte = 0x41
    }
}
