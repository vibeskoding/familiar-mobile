package com.vibeskoding.familiar.app.data.store.harness

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SqlSourcesTest {
    @Test
    fun splitsStatementsAndDropsComments() {
        val text = """
            -- header
            CREATE TABLE t (a INTEGER); -- tail
            q:
            SELECT 1;
        """.trimIndent()
        val statements = SqlSources.statements("a.sq", text)
        assertEquals(listOf("CREATE TABLE t (a INTEGER)", "q:\nSELECT 1"), statements.map { it.text })
    }

    @Test
    fun keepsSemicolonsAndDashesInsideStrings() {
        val text = """
            q:
            SELECT 'a;b -- c', "x;y" FROM t WHERE s = 'it''s;';
        """.trimIndent()
        val statements = SqlSources.statements("a.sq", text)
        assertEquals(1, statements.size)
        assertTrue(statements.single().text.contains("'it''s;'"))
    }

    @Test
    fun emptyAndCommentOnlyInputHaveNoStatements() {
        assertEquals(emptyList(), SqlSources.statements("a.sq", ""))
        assertEquals(emptyList(), SqlSources.statements("a.sq", "-- nothing\n-- here"))
    }

    @Test
    fun aLastStatementWithoutSemicolonIsKept() {
        assertEquals(1, SqlSources.statements("a.sq", "q:\nSELECT 1").size)
    }

    @Test
    fun readsLabelsAndTheBoundedReason() {
        val queries = SqlSources.queriesIn(
            "a.sq",
            """
            CREATE TABLE t (a INTEGER);
            -- bounded: primary key lookup
            byKey:
            SELECT a FROM t WHERE a = :a;
            all:
            SELECT a FROM t LIMIT :n;
            """.trimIndent(),
        )
        assertEquals(listOf("byKey", "all"), queries.map { it.name })
        assertEquals("primary key lookup", queries[0].boundedReason)
        assertNull(queries[1].boundedReason)
        assertEquals("SELECT a FROM t WHERE a = :a", queries[0].sql)
    }

    @Test
    fun aBoundedCommentWithoutReasonIsKeptAsBlank() {
        val query = SqlSources.queriesIn("a.sq", "-- bounded:\nq:\nSELECT 1;").single()
        assertEquals("", query.boundedReason)
    }

    @Test
    fun anUnrecognisedStatementFailsInsteadOfBeingSkipped() {
        assertFailsWith<IllegalStateException> { SqlSources.queriesIn("a.sq", "SELECT 1;") }
        assertFailsWith<IllegalStateException> {
            SqlSources.queriesIn(
                "a.sq",
                "CREATE TRIGGER x AFTER INSERT ON t BEGIN SELECT 1; END;",
            )
        }
    }

    @Test
    fun readsEveryQueryOfTheApp() {
        val names = SqlSources.queries().map { it.id }
        assertTrue(names.isNotEmpty())
        assertEquals(names.size, names.toSet().size, "query names are unique per file")
    }
}
