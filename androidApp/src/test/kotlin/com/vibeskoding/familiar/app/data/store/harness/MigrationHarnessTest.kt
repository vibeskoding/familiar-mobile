package com.vibeskoding.familiar.app.data.store.harness

import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The migration harness proved on a fixture of its own (the app has no migration yet, so version 1 has no
 * predecessor): a good migration passes and each kind of loss fails, which is the negative proof of gate TE-124.
 */
class MigrationHarnessTest {
    @TempDir
    lateinit var directory: Path

    private class Fixture(private val migration: List<String>) : MigrationSubject {
        override val latestVersion: Int = 2

        override fun createAt(version: Int, file: Path) = connect(file).use { c ->
            listOf(
                "CREATE TABLE parent (id INTEGER PRIMARY KEY, name TEXT NOT NULL)",
                "CREATE TABLE child (id INTEGER PRIMARY KEY, parent_id INTEGER NOT NULL REFERENCES parent (id)," +
                    " note TEXT)",
                "CREATE TABLE counter (id INTEGER PRIMARY KEY AUTOINCREMENT, label TEXT NOT NULL)",
            ).forEach { sql -> c.createStatement().use { it.execute(sql) } }
        }

        override fun migrate(file: Path, from: Int, to: Int) = connect(file).use { c ->
            migration.forEach { sql -> c.createStatement().use { it.execute(sql) } }
        }

        private fun connect(file: Path): Connection = DriverManager.getConnection("jdbc:sqlite:$file")
    }

    private val seed = listOf(
        "INSERT INTO parent VALUES (1, 'a'), (2, 'ünï 🚀')",
        "INSERT INTO child VALUES (1, 1, 'x'), (2, 2, NULL)",
        "INSERT INTO counter (label) VALUES ('one'), ('two'), ('three')",
        "DELETE FROM counter WHERE label = 'three'",
    )

    private fun run(vararg migration: String, case: MigrationCase = MigrationCase(1, seed)): List<String> =
        MigrationHarness(Fixture(migration.toList()), directory).run(case)

    @Test
    fun aMigrationThatKeepsEveryRowPasses() {
        assertEquals(
            emptyList(),
            run("ALTER TABLE child ADD COLUMN done INTEGER NOT NULL DEFAULT 0", "CREATE TABLE extra (id INTEGER)"),
        )
    }

    @Test
    fun aMigrationWithoutStatementsPasses() {
        assertEquals(emptyList(), run())
    }

    @Test
    fun deletingRowsFails() {
        assertEquals(listOf("2 row(s) lost or changed in child"), run("DELETE FROM child").filter { "child" in it })
    }

    @Test
    fun aTableRebuiltWithoutAllRowsFails() {
        val failures = run(
            "CREATE TABLE parent_new (id INTEGER PRIMARY KEY, name TEXT NOT NULL)",
            "INSERT INTO parent_new SELECT id, name FROM parent WHERE id = 1",
            "DROP TABLE parent",
            "ALTER TABLE parent_new RENAME TO parent",
        )
        assertEquals(listOf("1 row(s) lost or changed in parent"), failures.filter { "row(s)" in it })
    }

    @Test
    fun anUndeclaredDroppedTableFails() {
        assertEquals(listOf("lost table counter"), run("DROP TABLE counter"))
    }

    @Test
    fun aDeclaredDroppedTablePasses() {
        assertEquals(
            emptyList(),
            run("DROP TABLE counter", case = MigrationCase(1, seed, droppedTables = setOf("counter"))),
        )
    }

    @Test
    fun anUndeclaredDroppedColumnFails() {
        val failures = run(
            "CREATE TABLE child_new (id INTEGER PRIMARY KEY, parent_id INTEGER NOT NULL)",
            "INSERT INTO child_new SELECT id, parent_id FROM child",
            "DROP TABLE child",
            "ALTER TABLE child_new RENAME TO child",
        )
        assertEquals(listOf("lost column child.note"), failures)
    }

    @Test
    fun aDeclaredDroppedColumnPasses() {
        val case = MigrationCase(1, seed, droppedColumns = setOf("child.note"))
        val failures = run(
            "CREATE TABLE child_new (id INTEGER PRIMARY KEY, parent_id INTEGER NOT NULL)",
            "INSERT INTO child_new SELECT id, parent_id FROM child",
            "DROP TABLE child",
            "ALTER TABLE child_new RENAME TO child",
            case = case,
        )
        assertEquals(emptyList(), failures)
    }

    @Test
    fun aRewrittenValueFailsUnlessDeclaredAndChecked() {
        val rewrite = "UPDATE parent SET name = upper(name)"
        assertEquals(listOf("2 row(s) lost or changed in parent"), run(rewrite))
        val declared = MigrationCase(1, seed, rewrittenColumns = setOf("parent.name"), extraCheck = { c ->
            val names = c.createStatement().use { s ->
                s.executeQuery("SELECT name FROM parent ORDER BY id").use { r ->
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
            if (names == listOf("A", "üNï 🚀")) emptyList() else listOf("rewritten names are $names")
        })
        assertEquals(emptyList(), run(rewrite, case = declared))
        val wrong = MigrationCase(
            1,
            seed,
            rewrittenColumns = setOf("parent.name"),
            extraCheck = { listOf("the new value is wrong") },
        )
        assertEquals(listOf("the new value is wrong"), run(rewrite, case = wrong))
    }

    @Test
    fun aSeedThatLeavesATableEmptyProvesNothingAndFails() {
        val thin = MigrationCase(1, listOf("INSERT INTO parent VALUES (1, 'a')"))
        assertEquals(
            listOf("thin table child: 0 seed row(s), needs 1", "thin table counter: 0 seed row(s), needs 1"),
            run(case = thin),
        )
    }

    @Test
    fun aSeedBelowTheRequiredRowsPerTableFails() {
        val demanding = MigrationCase(1, seed, minimumRowsPerTable = 3)
        assertEquals(
            listOf(
                "thin table child: 2 seed row(s), needs 3",
                "thin table counter: 2 seed row(s), needs 3",
                "thin table parent: 2 seed row(s), needs 3",
            ),
            run(case = demanding),
        )
    }

    @Test
    fun aResetAutoincrementCounterFails() {
        val failures = run(
            "CREATE TABLE counter_new (id INTEGER PRIMARY KEY AUTOINCREMENT, label TEXT NOT NULL)",
            "INSERT INTO counter_new SELECT id, label FROM counter",
            "DROP TABLE counter",
            "ALTER TABLE counter_new RENAME TO counter",
        )
        assertEquals(listOf("sequence went back for counter: 3 -> 2"), failures)
    }

    @Test
    fun aDanglingForeignKeyFails() {
        val failures = run("DELETE FROM parent WHERE id = 2")
        assertEquals(true, failures.any { it.startsWith("foreign key check") }, "found $failures")
    }

    @Test
    fun theSeededLossyMigrationOfTheGateFails() {
        // The same loss as gate-seeds/lossy-migration: a migration that deletes the rows of a table.
        val failures = run("DELETE FROM parent", "DELETE FROM child")
        assertEquals(true, failures.any { it == "2 row(s) lost or changed in parent" }, "found $failures")
    }
}
