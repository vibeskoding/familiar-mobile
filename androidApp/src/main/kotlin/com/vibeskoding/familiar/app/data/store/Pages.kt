package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.Query

/** Rows per page when a whole set is read; the set itself has no limit. */
internal const val PAGE_SIZE: Long = 200L

/**
 * Reads a whole set in the order of its text key: [page] gives at most [PAGE_SIZE] rows after a key, and [keyOf] the
 * key of a row. The first page starts after the empty text, which is smaller than every key.
 */
internal fun <T : Any> allPages(keyOf: (T) -> String, page: (String) -> Query<T>): List<T> =
    generateSequence(page("").executeAsList()) { previous ->
        if (previous.size < PAGE_SIZE) null else page(keyOf(previous.last())).executeAsList()
    }.flatten().toList()
