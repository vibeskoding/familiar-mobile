package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private const val NAMESPACE = "computers.keys"
private const val KEY_SEPARATOR = "/"
private const val VALUE_SEPARATOR = " "

/** That the person replaced the saved identity of a computer: when, and both fingerprints (US-006.5). */
public data class KeyReplacement(val atMillis: Long, val before: String, val after: String)

/** The replaced identities of every computer, kept on the phone. An entry that cannot be read is left out. */
public class KeyReplacements(private val store: PhoneState) {
    /** Those of [computerId], the newest first. */
    public fun of(computerId: Long): Flow<List<KeyReplacement>> = store.entries(NAMESPACE)
        .map { read -> read.getOrNull().orEmpty().mapNotNull { (key, value) -> replacementOf(computerId, key, value) } }
        .map { all -> all.sortedByDescending { it.atMillis } }
        .distinctUntilChanged()

    public suspend fun record(computerId: Long, replacement: KeyReplacement): Outcome<Unit, RepositoryError> {
        val value = replacement.before + VALUE_SEPARATOR + replacement.after
        return store.write(NAMESPACE, mapOf(prefixOf(computerId) + replacement.atMillis to value))
    }

    /** Removes what is kept of a computer that is gone (US-009.4). */
    public suspend fun forget(computerId: Long): Outcome<Unit, RepositoryError> {
        val keys = store.entries(NAMESPACE).first().getOrNull().orEmpty().keys
        return store.write(NAMESPACE, keys.filter { it.startsWith(prefixOf(computerId)) }.associateWith { null })
    }

    private fun prefixOf(computerId: Long) = "$computerId$KEY_SEPARATOR"

    private fun replacementOf(computerId: Long, key: String, value: String): KeyReplacement? {
        if (!key.startsWith(prefixOf(computerId))) return null
        val at = key.removePrefix(prefixOf(computerId)).toLongOrNull()
        val (before, after) = value.split(VALUE_SEPARATOR).takeIf { it.size == 2 } ?: return null
        return at?.let { KeyReplacement(it, before, after) }
    }
}
