package com.vibeskoding.familiar.app.data.store

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/**
 * Opens the app database on Android (adapter for the platform SQLite). Every connection is configured here and nowhere
 * else: write-ahead logging, so readers never wait for the writer, and enforced foreign keys, which SQLite leaves off
 * by default (CLAUDE.md section 5, TE-06). A downgrade resets the file ([StoreDowngrade]) instead of failing to open.
 * The same policy is asserted on the JVM by `StoreConnectionTest` and on a
 * device by `AndroidStoreDriverTest`.
 */
internal object AndroidStoreDriver {
    /** File name of the database inside the app's private database directory. */
    const val DATABASE_NAME: String = "familiar.db"

    /** Opens, creates or migrates the database [name]; the caller owns the returned driver and closes it. */
    fun open(context: Context, name: String = DATABASE_NAME): SqlDriver = AndroidSqliteDriver(
        schema = FamiliarDatabase.Schema,
        context = context,
        name = name,
        callback = object : AndroidSqliteDriver.Callback(FamiliarDatabase.Schema) {
            override fun onConfigure(db: SupportSQLiteDatabase) {
                db.enableWriteAheadLogging()
                db.setForeignKeyConstraintsEnabled(true)
            }

            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                StoreDowngrade.reset(AndroidSqliteDriver(database = db, cacheSize = 1))
            }
        },
    )
}
