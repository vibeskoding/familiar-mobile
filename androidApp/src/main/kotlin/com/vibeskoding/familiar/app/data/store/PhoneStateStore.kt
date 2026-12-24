package com.vibeskoding.familiar.app.data.store

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/** The documents and preferences the app keeps on the phone, by namespace. */
internal class PhoneStateStore(private val database: FamiliarDatabase) {
    private val queries = database.phoneStateQueries

    /** Every entry of [namespace] as of one moment, read in pages; O(n) in its entries. */
    fun entries(namespace: String): Map<String, String> = database.transactionWithResult {
        allPages("", { it.key }) { queries.entriesAfter(namespace, it, PAGE_SIZE) }.associate { it.key to it.value_ }
    }

    /** Applies [changes] in one transaction; a null value removes the key. */
    fun write(namespace: String, changes: Map<String, String?>) {
        database.transaction {
            changes.forEach { (key, value) ->
                if (value == null) queries.removeEntry(namespace, key) else queries.putEntry(namespace, key, value)
            }
        }
    }
}
