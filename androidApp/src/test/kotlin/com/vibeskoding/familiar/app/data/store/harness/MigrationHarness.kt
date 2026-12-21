package com.vibeskoding.familiar.app.data.store.harness

import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager

/** The database under test: how to build it at an old schema version and how to bring it to the latest. */
internal interface MigrationSubject {
    val latestVersion: Int

    /** Fills [file], which exists and is empty, with an empty database at schema [version]. */
    fun createAt(version: Int, file: Path)

    /** Migrates the database [file] from [from] to [to] the way the app does it at start-up. */
    fun migrate(file: Path, from: Int, to: Int)
}

/**
 * One migration under test: a database built at [fromVersion] is filled with [seed] (SQL `INSERT`s), migrated, and must
 * still hold every row. Whatever a migration changes on purpose is declared: [droppedTables], [droppedColumns] and
 * [rewrittenColumns] (both as `table.column`; a rewritten value is verified by [extraCheck], not by equality).
 */
internal class MigrationCase(
    val fromVersion: Int,
    val seed: List<String>,
    /** Seed rows every table of the old schema must hold; one row hides a rebuild that keeps only the first. */
    val minimumRowsPerTable: Int = 1,
    val droppedTables: Set<String> = emptySet(),
    val droppedColumns: Set<String> = emptySet(),
    val rewrittenColumns: Set<String> = emptySet(),
    val extraCheck: (Connection) -> List<String> = { emptyList() },
)

/**
 * Gate TE-124: a migration runs on a database built at the previous version, with data, and loses none of it. It
 * returns the violations (empty means the migration passed):
 *  - `thin table`: a table of the old schema has fewer seed rows than the case demands, so the case would prove too
 *    little about it;
 *  - `lost table` / `lost column`: something disappeared without being declared;
 *  - `rows lost or changed`: a row of the old database is no longer there (compared over the retained columns);
 *  - `sequence went back`: an AUTOINCREMENT counter is lower than before, so ids would be reused;
 *  - `foreign key check` / `integrity check`: the migrated file is inconsistent.
 * Time and space are O(total rows) of the seed, which is a handful of rows.
 */
internal class MigrationHarness(private val subject: MigrationSubject, private val workDirectory: Path) {
    /** Runs [case] and migrates to [to] (the latest version unless a test needs a shorter hop). */
    fun run(case: MigrationCase, to: Int = subject.latestVersion): List<String> {
        val file = Files.createTempFile(workDirectory, "migration-${case.fromVersion}-", ".db")
        subject.createAt(case.fromVersion, file)
        val before = connect(file).use { connection ->
            case.seed.forEach { statement -> connection.createStatement().use { it.execute(statement) } }
            Snapshot.of(connection)
        }
        subject.migrate(file, case.fromVersion, to)
        return connect(file).use { connection ->
            val after = Snapshot.of(connection)
            thinTables(before, case.minimumRowsPerTable) + compare(before, after, case) +
                consistency(connection) + case.extraCheck(connection)
        }
    }

    private fun thinTables(before: Snapshot, minimum: Int): List<String> =
        before.tables.filter { (_, table) -> table.rows.size < minimum }
            .map { (name, table) -> "thin table $name: ${table.rows.size} seed row(s), needs $minimum" }

    private fun compare(before: Snapshot, after: Snapshot, case: MigrationCase): List<String> {
        val keptTables = before.tables.filterKeys { it !in case.droppedTables }
        return keptTables.flatMap { (name, old) ->
            val new = after.tables[name] ?: return@flatMap listOf("lost table $name")
            val declared = case.droppedColumns + case.rewrittenColumns
            val kept = old.columns.filter { "$name.$it" !in declared }
            val present = kept.filter { it in new.columns }
            val missing = (kept - present.toSet()).map { "lost column $name.$it" }
            missing + rowsLost(name, old, new, present) + sequenceWentBack(name, before, after)
        }
    }

    private fun rowsLost(name: String, old: TableData, new: TableData, columns: List<String>): List<String> {
        val have = new.project(columns).groupingBy { it }.eachCount()
        val lost = old.project(columns).groupingBy { it }.eachCount().entries.sumOf { (row, count) ->
            maxOf(
                0,
                count - (have[row] ?: 0),
            )
        }
        return if (lost > 0) listOf("$lost row(s) lost or changed in $name") else emptyList()
    }

    private fun sequenceWentBack(name: String, before: Snapshot, after: Snapshot): List<String> {
        val old = before.sequences[name] ?: return emptyList()
        val new = after.sequences[name] ?: 0L
        return if (new < old) listOf("sequence went back for $name: $old -> $new") else emptyList()
    }

    private fun consistency(connection: Connection): List<String> {
        val foreign = connection.createStatement().use { s ->
            s.executeQuery("PRAGMA foreign_key_check").use { r ->
                generateSequence {
                    if (r.next()) {
                        r.getString(
                            1,
                        )
                    } else {
                        null
                    }
                }.toList()
            }
        }
        val integrity = connection.createStatement().use { s ->
            s.executeQuery("PRAGMA integrity_check").use { r ->
                r.next()
                r.getString(
                    1,
                )
            }
        }
        return foreign.map { "foreign key check: dangling row in $it" } +
            if (integrity == "ok") {
                emptyList()
            } else {
                listOf(
                    "integrity check: $integrity",
                )
            }
    }

    private fun connect(file: Path): Connection = DriverManager.getConnection("jdbc:sqlite:$file?foreign_keys=true")

    private class TableData(val columns: List<String>, val rows: List<Map<String, String>>) {
        /** The rows reduced to [kept] columns, as comparable strings. */
        fun project(kept: List<String>): List<String> = rows.map { row ->
            kept.joinToString("\u0001") { row.getValue(it) }
        }
    }

    private class Snapshot(val tables: Map<String, TableData>, val sequences: Map<String, Long>) {
        companion object {
            const val TABLE_NAMES =
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name"

            fun of(connection: Connection): Snapshot {
                val names = connection.createStatement().use { s ->
                    s.executeQuery(TABLE_NAMES).use { r ->
                        generateSequence { if (r.next()) r.getString(1) else null }.toList()
                    }
                }
                val tables = names.associateWith { name -> table(connection, name) }
                return Snapshot(tables, sequences(connection))
            }

            private fun table(connection: Connection, name: String): TableData = connection.createStatement().use { s ->
                s.executeQuery("SELECT * FROM \"$name\"").use { r ->
                    val meta = r.metaData
                    val columns = (1..meta.columnCount).map { meta.getColumnName(it) }
                    val rows = generateSequence {
                        if (r.next()) {
                            columns.mapIndexed { i, c ->
                                c to describe(
                                    r.getObject(i + 1),
                                )
                            }.toMap()
                        } else {
                            null
                        }
                    }.toList()
                    TableData(columns, rows)
                }
            }

            private fun sequences(connection: Connection): Map<String, Long> = connection.createStatement().use { s ->
                val exists = s.executeQuery("SELECT 1 FROM sqlite_master WHERE name = 'sqlite_sequence'").use {
                    it.next()
                }
                if (!exists) return emptyMap()
                s.executeQuery("SELECT name, seq FROM sqlite_sequence").use { r ->
                    generateSequence { if (r.next()) r.getString(1) to r.getLong(2) else null }.toMap()
                }
            }

            /** Type-tagged text, so the integer 1 and the text "1" differ and a blob compares by content. */
            private fun describe(value: Any?): String = when (value) {
                null -> "NULL"
                is ByteArray -> "blob:" + value.joinToString("") { "%02x".format(it) }
                else -> "${value::class.simpleName}:$value"
            }
        }
    }
}
