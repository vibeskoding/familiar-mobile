package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/** Seeded violation (tools/gates/seeds.tsv): a store operation with two writes and no entry in the audit coverage test. */
internal class SeededBookmarkStore(private val database: FamiliarDatabase) {
    fun addTwo(computerId: Long) {
        database.bookmarkQueries.addBookmark(computerId, "s", "first", 0L)
        database.bookmarkQueries.addBookmark(computerId, "s", "second", 0L)
    }
}
