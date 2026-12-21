package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.harness.QueryPlanChecker
import com.vibeskoding.familiar.app.data.store.harness.SqlSources
import com.vibeskoding.familiar.app.data.store.support.TestStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Gate TE-124: every query of the app, read from the SQL sources, is served by an index. */
class AppQueryPlanTest {
    @Test
    fun everyAppQueryIsServedByAnIndex() {
        val queries = SqlSources.queries()
        assertTrue(queries.size > 30, "the harness must see the queries, found ${queries.size}")
        TestStore.inMemory().use { store ->
            val violations = QueryPlanChecker.checkAll(store.driver, queries)
            assertEquals(emptyList(), violations.map { it.toString() }, "queries without an index or a bound")
        }
    }

    @Test
    fun everyBoundedExemptionNamesItsReason() {
        val exempt = SqlSources.queries().filter { it.boundedReason != null }
        assertTrue(exempt.isNotEmpty())
        assertEquals(emptyList(), exempt.filter { it.boundedReason.isNullOrBlank() }.map { it.id })
    }
}
