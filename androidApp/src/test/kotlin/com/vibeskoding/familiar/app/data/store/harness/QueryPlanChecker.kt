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
 *  - `unbounded`: a `SELECT` without `LIMIT` needs a `-- bounded: <reason>` comment, and the reason must not be blank;
 *  - `bounded-not-unique`: the comment is trusted only when the plan shows one row (a constant, an aggregate without
 *    `GROUP BY`, or a `SEARCH` fixing every column of a primary key or unique index with `=`, no `OR`, no `UNION`,
 *    no `IN` of several elements in any form, no expression in the index; both plan spellings `SEARCH t` and
 *    `SEARCH TABLE t` are read);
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
    private val groupBy = Regex("""\bGROUP\s+BY\b""", RegexOption.IGNORE_CASE)
    private val aggregate = Regex("""^\s*SELECT\s+(count|min|max|sum|avg|total)\s*\(""", RegexOption.IGNORE_CASE)
    private val search = Regex(
        """^SEARCH (?:TABLE )?(\S+)(?: AS \S+)? USING (?:COVERING )?(?:INDEX \S+|(?:INTEGER )?PRIMARY KEY) \((.*)\)$""",
    )
    private val equality = Regex("""^(\w+)=\?$""")
    private val inStart = Regex("""\bIN\s*\(""", RegexOption.IGNORE_CASE)
    private val compound = Regex("""\b(UNION|INTERSECT|EXCEPT)\b""", RegexOption.IGNORE_CASE)
    private val literal = Regex("""'(?:[^']|'')*'""")
    private val disjunction = Regex("""\bOR\b""", RegexOption.IGNORE_CASE)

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

    /** Judges one query against its [plan]; an empty list means it passes. [keys] is read from the schema. */
    fun check(query: SqlQuery, plan: List<PlanRow>, keys: UniqueKeys = UniqueKeys.NONE): List<PlanViolation> {
        val purge = isDeclaredPurge(query)
        val fromPlan = plan.mapNotNull { row ->
            when {
                fullScan.containsMatchIn(row.detail) -> violationUnless(purge, query, "full-scan", row.detail)
                tempSorter.containsMatchIn(row.detail) -> PlanViolation(query.id, "temp-sorter", row.detail)
                row.detail.contains("AUTOMATIC") -> PlanViolation(query.id, "automatic-index", row.detail)
                else -> null
            }
        }
        return fromPlan + unbounded(query, plan, keys)
    }

    private fun violationUnless(allowed: Boolean, query: SqlQuery, rule: String, detail: String): PlanViolation? =
        if (allowed) null else PlanViolation(query.id, rule, detail)

    private fun isDeclaredPurge(query: SqlQuery): Boolean =
        modifyStatement.containsMatchIn(query.sql) && !where.containsMatchIn(query.sql) &&
            !query.boundedReason.isNullOrBlank()

    private fun unbounded(query: SqlQuery, plan: List<PlanRow>, keys: UniqueKeys): List<PlanViolation> = when {
        !selectStatement.containsMatchIn(query.sql) || limit.containsMatchIn(query.sql) -> emptyList()

        query.boundedReason == null -> listOf(
            PlanViolation(query.id, "unbounded", "no LIMIT and no '-- bounded: <reason>' comment"),
        )

        query.boundedReason.isBlank() -> listOf(PlanViolation(query.id, "unbounded", "'-- bounded:' has no reason"))

        else -> notOneRow(query, plan, keys)
    }

    /**
     * A reasoned `-- bounded:` is trusted only when the plan shows it: one row. That is a constant row, an aggregate
     * without `GROUP BY`, or a `SEARCH` that fixes every column of a primary key or unique index.
     */
    private fun notOneRow(query: SqlQuery, plan: List<PlanRow>, keys: UniqueKeys): List<PlanViolation> {
        val searches = plan.mapNotNull { row -> search.matchEntire(row.detail)?.let { row to it } }
        val constant = plan.isNotEmpty() && plan.all { it.detail.startsWith("SCAN CONSTANT ROW") }
        val aggregate = aggregate.containsMatchIn(query.sql) && !groupBy.containsMatchIn(query.sql)
        val manyKeys = mayReturnSeveralRows(query.sql, plan)
        val lookups = searches.map { (row, match) ->
            Triple(
                row,
                match.groupValues[1],
                equalityColumns(match.groupValues[2]),
            )
        }
        val notUnique = lookups.filter { (_, table, columns) -> !keys.identifiesOneRow(table, columns) }
        return when {
            constant || aggregate -> emptyList()

            manyKeys -> listOf(
                PlanViolation(
                    query.id,
                    "bounded-not-unique",
                    "OR, a compound or IN with several elements returns several rows",
                ),
            )

            lookups.isEmpty() -> listOf(
                PlanViolation(query.id, "bounded-not-unique", "the plan has no key lookup: ${plan.map { it.detail }}"),
            )

            else -> notUnique.map { (row, table, columns) ->
                PlanViolation(
                    query.id,
                    "bounded-not-unique",
                    "${row.detail}: $columns is no primary or unique key of $table",
                )
            }
        }
    }

    /**
     * True when the statement can return several rows even though every `SEARCH` fixes a key: `OR`, a compound
     * (`UNION`, `INTERSECT`, `EXCEPT`, or a compound plan), or an `IN (...)` of several elements in any form. String
     * literals are blanked first, so `'or'` is not an `OR`.
     */
    private fun mayReturnSeveralRows(sql: String, plan: List<PlanRow>): Boolean {
        val code = literal.replace(sql, "''")
        return disjunction.containsMatchIn(code) || compound.containsMatchIn(code) ||
            plan.any { it.detail.contains("COMPOUND QUERY") } || inLists(code).any(::listsSeveral)
    }

    /** The text between the parentheses of every `IN (...)`, with nested parentheses matched. */
    private fun inLists(code: String): List<String> = inStart.findAll(code).map { match ->
        val start = match.range.last + 1
        var depth = 1
        var end = start
        while (end < code.length && depth > 0) {
            if (code[end] == '(') {
                depth++
            } else if (code[end] == ')') {
                depth--
            }
            end++
        }
        code.substring(start, if (depth == 0) end - 1 else end)
    }.toList()

    /** A comma outside nested parentheses, or a subquery, means several elements; one element is just an equality. */
    private fun listsSeveral(elements: String): Boolean {
        var depth = 0
        val topLevelComma = elements.any { char ->
            if (char == '(') {
                depth++
            } else if (char == ')') {
                depth--
            } else if (char == ',' && depth == 0) {
                return@any true
            }
            false
        }
        return topLevelComma || elements.contains("SELECT", ignoreCase = true)
    }

    /** The columns a `SEARCH` step fixes with `=`; a range (`<`, `>`) fixes nothing. */
    private fun equalityColumns(conditions: String): Set<String> =
        conditions.split(" AND ").mapNotNull { equality.matchEntire(it.trim())?.groupValues?.get(1) }.toSet()

    /** Plans and judges every query on [driver]; O(q) plans for q queries. */
    fun checkAll(driver: SqlDriver, queries: List<SqlQuery>): List<PlanViolation> {
        val keys = UniqueKeys.read(driver)
        return queries.flatMap { check(it, explain(driver, it.sql), keys) }
    }
}
