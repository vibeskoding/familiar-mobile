package com.vibeskoding.familiar.app.data.store

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/**
 * Opens the app database on Android (adapter for the platform SQLite). Every connection is configured here and nowhere
 * else: write-ahead logging, so readers never wait for the writer, and enforced foreign keys, which SQLite leaves off
 * by default (CLAUDE.md section 5, TE-06). The same policy is asserted on the JVM by `StoreConnectionTest` and on a
 * device by `AndroidStoreDriverTest`.
 *
 * A file written by a newer build is never opened for writing: its version is read first and the result is
 * [StoreOpenResult.StoreDowngradeDetected], with the file untouched (the open helper would otherwise stamp the lower
 * version into it, or throw at every start). [reset] is the explicit way out.
 */
internal object AndroidStoreDriver {
    /** File name of the database inside the app's private database directory. */
    const val DATABASE_NAME: String = "familiar.db"

    /**
     * The largest row that can be read back. Android's default of 2 MiB is less than one long draft or held message;
     * the memory is only reserved, and used as far as a row fills it.
     */
    private const val ROW_WINDOW_BYTES = 64L * 1024 * 1024

    /** Opens, creates or migrates the database [name]; the caller owns an [StoreOpenResult.Opened] driver. */
    fun open(context: Context, name: String = DATABASE_NAME): StoreOpenResult {
        downgradeOf(context, name)?.let { return it }
        return StoreOpenResult.Opened(
            AndroidSqliteDriver(
                schema = FamiliarDatabase.Schema,
                context = context,
                name = name,
                callback = object : AndroidSqliteDriver.Callback(FamiliarDatabase.Schema) {
                    override fun onConfigure(db: SupportSQLiteDatabase) {
                        db.enableWriteAheadLogging()
                        db.setForeignKeyConstraintsEnabled(true)
                    }
                },
                windowSizeBytes = ROW_WINDOW_BYTES,
            ),
        )
    }

    /** Whether a newer build wrote the file; reads its version only. */
    fun isFromNewerBuild(context: Context, name: String = DATABASE_NAME): Boolean = downgradeOf(context, name) != null

    private fun downgradeOf(context: Context, name: String) =
        StoreVersionGuard.check(fileVersion(context, name), FamiliarDatabase.Schema.version)

    /**
     * Empties the file of a newer build and makes it a current, empty store ([StoreDowngrade]); lost data stays lost.
     * The reset runs inside the open helper's own `onDowngrade`, one transaction with the version stamp: if the
     * reset fails both roll back, the file keeps its newer version and [open] reports the downgrade again, so the reset
     * can be retried. A file that is not newer is left alone.
     */
    fun reset(context: Context, name: String = DATABASE_NAME) {
        val driver = AndroidSqliteDriver(
            schema = FamiliarDatabase.Schema,
            context = context,
            name = name,
            callback = object : AndroidSqliteDriver.Callback(FamiliarDatabase.Schema) {
                override fun onConfigure(db: SupportSQLiteDatabase) {
                    db.setForeignKeyConstraintsEnabled(true)
                }

                override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    StoreDowngrade.reset(AndroidSqliteDriver(database = db, cacheSize = 1))
                }
            },
        )
        driver.use { it.executeQuery(null, "SELECT 1", { cursor -> QueryResult.Value(cursor.next().value) }, 0) }
    }

    /**
     * `user_version` of the file, read without writing; 0 when there is no file yet or it cannot be read. A corrupt
     * file makes the read-only open throw (and Android's default handler deletes it): 0 lets the normal open below
     * run, which recovers by creating a new store, so a corrupt file never crashes the start (US-018.3).
     */
    @Suppress("SwallowedException") // reason: an unreadable file is not a newer one; the open helper recovers from it
    private fun fileVersion(context: Context, name: String): Long {
        val file = context.getDatabasePath(name)
        if (!file.exists()) return 0L
        return try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { it.version.toLong() }
        } catch (_: SQLiteException) {
            0L
        }
    }
}
