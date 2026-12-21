package com.vibeskoding.familiar.app.data.store.harness

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/** A probe, never called: an extension function on the database is a static method of `StoreDiscoveryProbesKt`. */
internal fun FamiliarDatabase.probeExtensionWithTwoWrites(computerId: Long) {
    bookmarkQueries.addBookmark(computerId, "s", "first", 0L)
    bookmarkQueries.addBookmark(computerId, "s", "second", 0L)
}

/** A probe, never called: the database is not the first parameter. */
internal fun probeDatabaseAsSecondParameter(computerId: Long, database: FamiliarDatabase) {
    database.bookmarkQueries.addBookmark(computerId, "s", "first", 0L)
    database.bookmarkQueries.addBookmark(computerId, "s", "second", 0L)
}

/** A probe, never called: an `object` whose method takes the database. */
internal object ProbeObjectStore {
    fun addTwo(database: FamiliarDatabase, computerId: Long) {
        database.bookmarkQueries.addBookmark(computerId, "s", "first", 0L)
        database.bookmarkQueries.addBookmark(computerId, "s", "second", 0L)
    }
}
