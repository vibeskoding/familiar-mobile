package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.PhoneStateStore
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.data.PhoneState
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** [PhoneState] in the local store (pattern: Repository). It must be the only writer of its table in the process. */
internal class SqlPhoneState(private val store: LocalStore) : PhoneState {
    /** Counts the writes of each namespace, so that only the collectors of that namespace read again. */
    private val writes = MutableStateFlow<Map<String, Long>>(emptyMap())

    override fun entries(namespace: String): Flow<Outcome<Map<String, String>, RepositoryError>> = writes
        .map { it[namespace] ?: 0L }
        .distinctUntilChanged()
        .map { store.use { database -> PhoneStateStore(database).entries(namespace) } }

    override suspend fun write(namespace: String, changes: Map<String, String?>): Outcome<Unit, RepositoryError> {
        val written = store.use { database -> PhoneStateStore(database).write(namespace, changes) }
        if (written is Outcome.Success) writes.update { it + (namespace to (it[namespace] ?: 0L) + 1) }
        return written
    }
}
