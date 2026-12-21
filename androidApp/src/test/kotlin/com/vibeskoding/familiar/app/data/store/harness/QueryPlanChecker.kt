package com.vibeskoding.familiar.app.data.store.harness

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/** One row of `EXPLAIN QUERY PLAN`: the node, its parent and the human-readable step. */
internal data class PlanRow(val id: Int, val parent: Int, val detail: String)

/** A rule the query broke: [rule] is a stable key, [detail] says what the plan showed. */
internal data class PlanViolation(val query: String, val rule: String, val detail: String) {
    override fun toString(): String = "[$rule] $query: $detail"
}

/**
 * Gate TE-124: every query must be served by an index. Judged from the plan SQLite itself produces, never from the
 * query text alone, with these rules:
 *  - `full-scan`: a step `SCAN <table>` (with or without `USING INDEX`) reads every row of the table, so the `WHERE`
 *    has no index. Reads are paged with a range predicate on a key (`id < ?`), which plans as `SEARCH`;
 *  - `temp-sorter`: `USE TEMP B-TREE FOR ORDER BY / GROUP BY / DISTINCT` means no index serves the ordering;
 *  - `automatic-index`: SQLite built a throw-away index for a join, so the real one is missing;
 *  - `unbounded`: a `SELECT` without `LIMIT` needs a `-- bounded: <reason>` comment (a key lookup, an aggregate), and
 *    the reason must not be blank;
 *  - a `DELETE` or `UPDATE` without `WHERE` is a whole-table purge: it scans by nature, so a `-- bounded: <reason>`
 *    comment is what allows it (without the comment it is a `full-scan`).
 * The plan depends on the schema and the SQLite version, not on the rows, so an empty database proves it. Run it
 * against `sqlite_stat1` data only if the app ever runs `ANALYZE`.
 */
internal object QueryPlanChecker {
    private val fullScan = Regex("""^SCAN (?!CONSTANT ROW|SUBQUERY)\S""")
    private val tempSorter = Regex("""^USE TEMP B-TREE FOR""")
    private val limit = Regex("""\bLIMIT\b""", RegexOption.IGNORE_CASE)
    private val selectStatement = Regex("""^\s*(SELECT|WITH)\b""", RegexOption.IGNORE_CASE)
    private val modifyStatement = Regex("""^\s*(DELETE|UPDATE)\b""", RegexOption.IGNORE_CASE)
    private val where = Regex("""\bWHERE\b""", RegexOption.IGNORE_CASE)

    /** The plan of [sql] on [driver]; parameters stay unbound, which does not change the plan. */
    fun explain(driver: SqlDriver, sql: String): List<PlanRow> = driver.executeQuery(
        identifier = null,
        sql = "EXPLAIN QUERY PLAN $sql",
        mapper = { cursor ->
            val rows = mutableListOf<PlanRow>()
            while (cursor.next().value) {
                rows += PlanRow(
                    id = requireNotNull(cursor.getLong(0)).toInt(),
                    parent = requireNotNull(cursor.getLong(1)).toInt(),
                    detail = requireNotNull(cursor.getString(3)),
                )
            }
            QueryResult.Value(rows.toList())
        },
        parameters = 0,
    ).value

    /** Judges one query against its [plan]; an empty list means it passes. */
    fun check(query: SqlQuery, plan: List<PlanRow>): List<PlanViolation> {
        val purge = isDeclaredPurge(query)
        val fromPlan = plan.mapNotNull { row ->
            when {
                fullScan.containsMatchIn(row.detail) -> if (purge) {
                    null
                } else {
                    PlanViolation(
                        query.id,
                        "full-scan",
                        row.detail,
                    )
                }

                tempSorter.containsMatchIn(row.detail) -> PlanViolation(query.id, "temp-sorter", row.detail)

                row.detail.contains("AUTOMATIC") -> PlanViolation(query.id, "automatic-index", row.detail)

                else -> null
            }
        }
        return fromPlan + unbounded(query)
    }

    private fun isDeclaredPurge(query: SqlQuery): Boolean =
        modifyStatement.containsMatchIn(query.sql) && !where.containsMatchIn(query.sql) &&
            !query.boundedReason.isNullOrBlank()

    private fun unbounded(query: SqlQuery): List<PlanViolation> = when {
        !selectStatement.containsMatchIn(query.sql) || limit.containsMatchIn(query.sql) -> emptyList()

        query.boundedReason == null -> listOf(
            PlanViolation(query.id, "unbounded", "no LIMIT and no '-- bounded: <reason>' comment"),
        )

        query.boundedReason.isBlank() -> listOf(PlanViolation(query.id, "unbounded", "'-- bounded:' has no reason"))

        else -> emptyList()
    }

    /** Plans and judges every query on [driver]; O(q) plans for q queries. */
    fun checkAll(driver: SqlDriver, queries: List<SqlQuery>): List<PlanViolation> =
        queries.flatMap { check(it, explain(driver, it.sql)) }
}
