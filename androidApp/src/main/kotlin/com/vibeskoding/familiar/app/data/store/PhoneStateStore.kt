package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/** The documents and preferences the app keeps on the phone, by namespace. */
internal class PhoneStateStore(private val database: FamiliarDatabase) {
    private val queries = database.phoneStateQueries

    /** Every entry of [namespace] as of one moment, read in pages; O(n) in its entries. */
    fun entries(namespace: String): Map<String, String> = database.transactionWithResult {
        generateSequence(page(namespace, after = "")) { previous ->
            if (previous.size < PAGE_SIZE) null else page(namespace, after = previous.last().key)
        }.flatten().associate { it.key to it.value_ }
    }

    /** Applies [changes] in one transaction; a null value removes the key. */
    fun write(namespace: String, changes: Map<String, String?>) {
        database.transaction {
            changes.forEach { (key, value) ->
                if (value == null) queries.removeEntry(namespace, key) else queries.putEntry(namespace, key, value)
            }
        }
    }

    private fun page(namespace: String, after: String) =
        queries.entriesAfter(namespace, after, PAGE_SIZE.toLong()).executeAsList()

    private companion object {
        const val PAGE_SIZE = 200
    }
}
