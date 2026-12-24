package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.Query

/** Rows per page when a whole set is read; the set itself has no limit. */
internal const val PAGE_SIZE: Long = 200L

/**
 * Reads a whole set in the order of its key: [page] gives at most [PAGE_SIZE] rows after a key, and [keyOf] the key of
 * a row. [first] is smaller than every key.
 */
internal fun <K : Any, T : Any> allPages(first: K, keyOf: (T) -> K, page: (K) -> Query<T>): List<T> =
    generateSequence(page(first).executeAsList()) { previous ->
        if (previous.size < PAGE_SIZE) null else page(keyOf(previous.last())).executeAsList()
    }.flatten().toList()
