package com.vibeskoding.familiar.app.data.store.support

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase

/** Synthetic rows for tests; nothing here is real data. */
internal object Fixtures {
    const val NOW_MS: Long = 1_700_000_000_000L

    /** Inserts a computer called [label] and returns its id. */
    fun computer(database: FamiliarDatabase, label: String = "workstation"): Long {
        database.computerQueries.insertComputer(
            label = label,
            host = "$label.local",
            port = 22L,
            username = "dev",
            accent = 0L,
            createdAtMs = NOW_MS,
        )
        return requireNotNull(database.computerQueries.computerByLabel(label).executeAsOneOrNull()).id
    }

    /** A SHA-256 sized byte array. */
    fun digest(fill: Byte = 1): ByteArray = ByteArray(DIGEST_BYTES) { fill }

    const val DIGEST_BYTES: Int = 32
}
