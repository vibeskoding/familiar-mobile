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

    const val ED25519: String = "ssh-ed25519"

    /** An SSH wire-format key blob in the shape the schema checks: length, type name, then 4 filler bytes. */
    fun hostKeyBlob(type: String, declaredLength: Int = type.toByteArray().size): ByteArray {
        val name = type.toByteArray()
        val length = ByteArray(LENGTH_PREFIX_BYTES) { i ->
            val shift = BITS_PER_BYTE * (LENGTH_PREFIX_BYTES - 1 - i)
            (declaredLength shr shift).toByte()
        }
        return length + name + ByteArray(FILLER_BYTES) { it.toByte() }
    }

    /** A SQL blob literal such as `x'0a0b'`. */
    fun hex(bytes: ByteArray): String = "x'" + bytes.joinToString("") { "%02x".format(it) } + "'"

    /** A SHA-256 sized byte array. */
    fun digest(fill: Byte = 1): ByteArray = ByteArray(DIGEST_BYTES) { fill }

    const val DIGEST_BYTES: Int = 32
    private const val LENGTH_PREFIX_BYTES = 4
    private const val FILLER_BYTES = 4
    private const val BITS_PER_BYTE = 8
}
