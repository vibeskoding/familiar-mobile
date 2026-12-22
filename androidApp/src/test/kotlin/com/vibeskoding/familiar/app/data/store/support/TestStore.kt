package com.vibeskoding.familiar.app.data.store.support

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.vibeskoding.familiar.app.data.store.StoreDatabase
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import java.nio.file.Path
import java.util.Properties

/** An open test database and the driver behind it. */
internal class OpenStore(val driver: SqlDriver) : AutoCloseable {
    val database: FamiliarDatabase = StoreDatabase.create(driver)

    override fun close() = driver.close()
}

/**
 * Opens the real schema on the JVM with SQLite (`sqlite-jdbc`). The connection policy is the one of
 * `AndroidStoreDriver`: foreign keys on and write-ahead logging. The in-memory variant (an anonymous temporary
 * database) cannot use WAL, so tests of the journal mode use [file].
 */
internal object TestStore {
    private const val URL_PREFIX = "jdbc:sqlite:"

    private fun policy(): Properties = Properties().apply {
        setProperty("foreign_keys", "true")
        setProperty("journal_mode", "WAL")
    }

    /** A new database in memory with the latest schema. */
    fun inMemory(): OpenStore = OpenStore(
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, policy(), FamiliarDatabase.Schema),
    )

    /** A new database file at [path] with the latest schema. */
    fun file(path: Path): OpenStore = OpenStore(JdbcSqliteDriver("$URL_PREFIX$path", policy(), FamiliarDatabase.Schema))

    /** A connection that skips the policy: foreign keys are off, as SQLite's default is. For negative tests only. */
    fun withoutPolicy(): OpenStore = OpenStore(
        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties(), FamiliarDatabase.Schema),
    )

    /** The value of `PRAGMA [name]` as text. */
    fun pragma(driver: SqlDriver, name: String): String = driver.executeQuery(
        identifier = null,
        sql = "PRAGMA $name",
        mapper = { cursor ->
            check(cursor.next().value) { "PRAGMA $name returned no row" }
            QueryResult.Value(requireNotNull(cursor.getString(0)))
        },
        parameters = 0,
    ).value

    /** Runs [sql], which has no result rows, and returns the number of rows it changed. */
    fun execute(driver: SqlDriver, sql: String): Long = driver.execute(null, sql, 0).value

    /** The single integer of a `SELECT` such as `SELECT count(*) ...`. */
    fun scalar(driver: SqlDriver, sql: String): Long = driver.executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor ->
            check(cursor.next().value) { "no row for: $sql" }
            QueryResult.Value(requireNotNull(cursor.getLong(0)))
        },
        parameters = 0,
    ).value

    /** The rows of a `SELECT` of [columns] text columns; `null` stays `null`. */
    fun rows(driver: SqlDriver, sql: String, columns: Int): List<List<String?>> = driver.executeQuery(
        identifier = null,
        sql = sql,
        mapper = { cursor ->
            val rows = mutableListOf<List<String?>>()
            while (cursor.next().value) {
                rows += (0 until columns).map { cursor.getString(it) }
            }
            QueryResult.Value(rows.toList())
        },
        parameters = 0,
    ).value
}
