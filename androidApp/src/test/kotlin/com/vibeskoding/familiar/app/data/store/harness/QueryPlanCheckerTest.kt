package com.vibeskoding.familiar.app.data.store.harness

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.vibeskoding.familiar.app.data.store.support.TestStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** True and false positives and negatives of the plan checker, on a small schema (one indexed column, one bare). */
class QueryPlanCheckerTest {
    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { d ->
        listOf(
            "CREATE TABLE t (id INTEGER PRIMARY KEY, a INTEGER NOT NULL, b INTEGER NOT NULL)",
            "CREATE INDEX t_a ON t (a)",
            "CREATE TABLE u (id INTEGER PRIMARY KEY, t_id INTEGER NOT NULL)",
            "CREATE TABLE k (a INTEGER NOT NULL, b INTEGER NOT NULL, UNIQUE (a, b))",
            "CREATE TABLE w (a TEXT NOT NULL, b TEXT NOT NULL, PRIMARY KEY (a, b)) WITHOUT ROWID",
            "CREATE TABLE x (a TEXT NOT NULL, b TEXT NOT NULL)",
            "CREATE UNIQUE INDEX x_a_lower_b ON x (a, lower(b))",
        ).forEach { TestStore.execute(d, it) }
    }

    @AfterTest
    fun close() = driver.close()

    private fun rules(sql: String, bounded: String? = null): List<String> =
        QueryPlanChecker.checkAll(driver, listOf(SqlQuery("T.sq", "q", sql, bounded))).map { it.rule }

    // True positives: each query is wrong and must be reported.

    @Test
    fun aWhereOnAnUnindexedColumnIsAFullScan() {
        assertEquals(listOf("full-scan"), rules("SELECT id FROM t WHERE b = :b LIMIT 5"))
    }

    @Test
    fun anOrderByWithoutAnIndexNeedsASorter() {
        assertTrue("temp-sorter" in rules("SELECT id FROM t WHERE a = :a ORDER BY b LIMIT 5"))
    }

    @Test
    fun anUnindexedWriteIsAFullScan() {
        assertEquals(listOf("full-scan"), rules("DELETE FROM t WHERE b = :b"))
        assertEquals(listOf("full-scan"), rules("UPDATE t SET a = 1 WHERE b = :b"))
    }

    @Test
    fun aJoinOnAnUnindexedColumnIsReported() {
        val found = rules("SELECT t.id FROM t JOIN u ON u.t_id = t.id WHERE t.a = :a LIMIT 3")
        assertTrue(found.any { it == "full-scan" || it == "automatic-index" }, "found $found")
    }

    @Test
    fun aSelectWithoutLimitOrReasonIsUnbounded() {
        assertEquals(listOf("unbounded"), rules("SELECT id FROM t WHERE a = :a"))
    }

    @Test
    fun aBoundedCommentWithoutReasonDoesNotCount() {
        assertEquals(listOf("unbounded"), rules("SELECT id FROM t WHERE a = :a", bounded = ""))
    }

    @Test
    fun anOrderedFullIndexScanIsStillAFullScan() {
        assertTrue("full-scan" in rules("SELECT id FROM t ORDER BY a LIMIT 5"))
    }

    // True negatives: each query is fine and must pass.

    @Test
    fun anIndexedLookupPasses() {
        assertEquals(emptyList(), rules("SELECT id FROM t WHERE a = :a LIMIT 5"))
        assertEquals(emptyList(), rules("SELECT id FROM t WHERE a = :a ORDER BY id LIMIT 5"))
    }

    @Test
    fun aKeysetPageOnThePrimaryKeyPasses() {
        assertEquals(emptyList(), rules("SELECT id FROM t WHERE id < :before ORDER BY id DESC LIMIT :n"))
    }

    @Test
    fun aLookupWithAReasonPasses() {
        assertEquals(emptyList(), rules("SELECT a FROM t WHERE id = :id", bounded = "primary key lookup"))
        assertEquals(emptyList(), rules("SELECT count(*) FROM t WHERE a = :a", bounded = "one aggregate row"))
    }

    @Test
    fun writesWithAKeyOrWithoutAWhereDoNotScan() {
        assertEquals(emptyList(), rules("DELETE FROM t WHERE a = :a"))
        assertEquals(emptyList(), rules("DELETE FROM t"))
        assertEquals(emptyList(), rules("INSERT INTO t (a, b) VALUES (:a, :b)"))
        assertEquals(emptyList(), rules("UPDATE t SET b = :b WHERE id = :id"))
    }

    @Test
    fun aWholeTablePurgeScansAndNeedsItsReason() {
        val purge = "DELETE FROM t"
        val scan = listOf(PlanRow(2, 0, "SCAN t"))
        fun rules(sql: String, reason: String?) =
            QueryPlanChecker.check(SqlQuery("T.sq", "q", sql, reason), scan).map { it.rule }
        assertEquals(emptyList(), rules(purge, "purge on Clear cache"))
        assertEquals(emptyList(), rules("UPDATE t SET a = 0", "reset all"))
        assertEquals(listOf("full-scan"), rules(purge, null))
        assertEquals(listOf("full-scan"), rules(purge, ""))
        assertEquals(listOf("full-scan"), rules("DELETE FROM t WHERE b = :b", "purge"), "a WHERE is never a purge")
    }

    @Test
    fun aBoundedReasonOnAnIndexThatIsNotUniqueIsRejected() {
        assertEquals(listOf("bounded-not-unique"), rules("SELECT id FROM t WHERE a = :a", bounded = "key lookup"))
    }

    @Test
    fun aBoundedReasonOnAPartOfACompositeKeyIsRejected() {
        assertEquals(listOf("bounded-not-unique"), rules("SELECT 1 FROM k WHERE a = :a", bounded = "key lookup"))
        assertEquals(listOf("bounded-not-unique"), rules("SELECT 1 FROM w WHERE a = :a", bounded = "key lookup"))
    }

    @Test
    fun aBoundedReasonOnARangeIsRejected() {
        assertEquals(listOf("bounded-not-unique"), rules("SELECT id FROM t WHERE id > :id", bounded = "one row"))
    }

    @Test
    fun aBoundedReasonOnAFullUniqueOrPrimaryKeyPasses() {
        assertEquals(emptyList(), rules("SELECT 1 FROM k WHERE a = :a AND b = :b", bounded = "unique key"))
        assertEquals(emptyList(), rules("SELECT 1 FROM w WHERE a = :a AND b = :b", bounded = "primary key"))
        assertEquals(emptyList(), rules("SELECT 1 FROM t WHERE id = :id", bounded = "rowid"))
    }

    @Test
    fun aBoundedReasonOnSeveralKeysIsRejected() {
        val rejected = "bounded-not-unique"
        assertEquals(listOf(rejected), rules("SELECT id FROM t WHERE id IN (:x, :y)", bounded = "key"))
        assertEquals(listOf(rejected), rules("SELECT id FROM t WHERE id = :x OR id = :y", bounded = "key"))
        assertTrue(rejected in rules("SELECT id FROM t WHERE id IN (SELECT t_id FROM u)", bounded = "key"))
        assertEquals(emptyList(), rules("SELECT id FROM t WHERE id IN (:x)", bounded = "one key"))
    }

    @Test
    fun aBoundedReasonOnAnInListWithNestedCallsOrACompoundIsRejected() {
        val rejected = "bounded-not-unique"
        assertEquals(listOf(rejected), rules("SELECT id FROM t WHERE id IN (abs(:x), :y)", bounded = "key"))
        assertEquals(emptyList(), rules("SELECT id FROM t WHERE id IN (abs(:x))", bounded = "one key"))
        assertEquals(emptyList(), rules("SELECT id FROM t WHERE id IN (max(:x, :y))", bounded = "one key"))
        val union = "SELECT id FROM t WHERE id = :x UNION ALL SELECT id FROM t WHERE id = :y"
        assertTrue(rejected in rules(union, bounded = "key"))
        assertTrue(
            rejected in rules("SELECT id FROM t WHERE id = :x EXCEPT SELECT id FROM t WHERE id = :y", bounded = "key"),
        )
    }

    @Test
    fun anOrOrInInsideAStringLiteralIsNotAnOrOrIn() {
        assertEquals(
            emptyList(),
            rules("SELECT 1 FROM k WHERE a = :a AND b = 'x or in (1, 2)'", bounded = "unique key"),
        )
    }

    @Test
    fun anIndexWithAnExpressionColumnIsNoKey() {
        assertEquals(listOf("bounded-not-unique"), rules("SELECT 1 FROM x WHERE a = :a", bounded = "key"))
    }

    @Test
    fun readsTheOlderTablePlanSpellingForKeys() {
        val keys = UniqueKeys.read(driver)
        val query = SqlQuery("T.sq", "q", "SELECT a FROM t WHERE id = :id", "key")
        fun rules(detail: String) = QueryPlanChecker.check(query, listOf(PlanRow(2, 0, detail)), keys).map { it.rule }
        assertEquals(emptyList(), rules("SEARCH TABLE t USING INTEGER PRIMARY KEY (rowid=?)"))
        assertEquals(emptyList(), rules("SEARCH t USING INTEGER PRIMARY KEY (rowid=?)"))
        assertEquals(listOf("bounded-not-unique"), rules("SEARCH TABLE t USING INDEX t_a (a=?)"))
        assertEquals(listOf("bounded-not-unique"), rules("SEARCH t USING INDEX t_a (a=?)"))
    }

    @Test
    fun aGroupedAggregateIsNotOneRow() {
        assertEquals(emptyList(), rules("SELECT count(*) FROM t WHERE a = :a", bounded = "one aggregate row"))
        assertTrue(
            "bounded-not-unique" in rules("SELECT count(*) FROM t WHERE a = :a GROUP BY b", bounded = "aggregate"),
        )
    }

    @Test
    fun aConstantRowIsNotATableScan() {
        assertEquals(emptyList(), rules("SELECT 1", bounded = "constant"))
    }

    // The judgement itself, on plans as older and newer SQLite versions print them.

    @Test
    fun readsBothPlanSpellings() {
        val query = SqlQuery("T.sq", "q", "SELECT 1 LIMIT 1", null)
        fun rules(detail: String) = QueryPlanChecker.check(query, listOf(PlanRow(2, 0, detail))).map { it.rule }
        assertEquals(listOf("full-scan"), rules("SCAN t"))
        assertEquals(listOf("full-scan"), rules("SCAN TABLE t"))
        assertEquals(listOf("full-scan"), rules("SCAN t USING COVERING INDEX t_a"))
        assertEquals(emptyList(), rules("SEARCH t USING INDEX t_a (a=?)"))
        assertEquals(emptyList(), rules("SEARCH TABLE t USING INTEGER PRIMARY KEY (rowid=?)"))
        assertEquals(emptyList(), rules("SCAN CONSTANT ROW"))
        assertEquals(emptyList(), rules("SCAN SUBQUERY 1"))
        assertEquals(listOf("temp-sorter"), rules("USE TEMP B-TREE FOR ORDER BY"))
        assertEquals(listOf("automatic-index"), rules("SEARCH u USING AUTOMATIC COVERING INDEX (t_id=?)"))
    }

    @Test
    fun theSeededUnindexedQueryOfTheGateFails() {
        // The same query as gate-seeds/unindexed-query: a lookup by a column that has no index.
        val seeded = SqlQuery(
            "SeededUnindexed.sq",
            "seededUnindexedLookup",
            "SELECT id FROM t WHERE b = :b LIMIT 1",
            null,
        )
        val violations = QueryPlanChecker.checkAll(driver, listOf(seeded))
        assertEquals(1, violations.size)
        assertEquals("[full-scan] SeededUnindexed.sq:seededUnindexedLookup: SCAN t", violations.single().toString())
    }
}
