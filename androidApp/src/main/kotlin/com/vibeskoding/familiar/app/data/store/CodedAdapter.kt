package com.vibeskoding.familiar.app.data.store

import app.cash.sqldelight.ColumnAdapter
import com.vibeskoding.familiar.app.feature.records.Coded

/**
 * Maps an enum to its text column and back through [codeOf]; a code that no entry has fails loudly instead of
 * defaulting. The session state is the enum of `shared-core` (wire name `key`), the other closed sets are [Coded].
 */
internal class CodedAdapter<T : Enum<T>>(entries: Collection<T>, private val codeOf: (T) -> String) :
    ColumnAdapter<T, String> {
    private val byCode: Map<String, T> = entries.associateBy(codeOf)

    override fun decode(databaseValue: String): T =
        checkNotNull(byCode[databaseValue]) { "unknown code '$databaseValue' in a closed-set column" }

    override fun encode(value: T): String = codeOf(value)
}

/** The adapter of a [Coded] enum. */
internal fun <T> codedAdapter(entries: Collection<T>): CodedAdapter<T> where T : Enum<T>, T : Coded =
    CodedAdapter(entries) { it.code }
