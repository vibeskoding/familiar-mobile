package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.connection.ConnectionEvent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** The connections of the saved computers by the computer's id; [open] makes the one of a new computer. */
internal class ConnectionRegistry(private val open: (Computer) -> ComputerConnection) {
    private class Entry(val address: SshAddress, val connection: ComputerConnection)

    /** `null` until the saved computers are known for the first time. */
    private val entries = MutableStateFlow<Map<Long, Entry>?>(null)

    fun current(): Map<Long, ComputerConnection> = entries.value.orEmpty().mapValues { it.value.connection }

    /** The connection to the computer [id], once the saved computers are known; `null` for an unknown one. */
    suspend fun find(id: Long): ComputerConnection? = entries.filterNotNull().first()[id]?.connection

    /** One [part] of every connection, now and after every change. O(n) for each change, n = saved computers. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T> perComputer(part: (ComputerConnection) -> Flow<T>): Flow<Map<Long, T>> =
        entries.filterNotNull().flatMapLatest { known ->
            val each = known.map { (id, entry) -> part(entry.connection).map { id to it } }
            if (each.isEmpty()) flowOf(emptyMap()) else combine(each) { it.toMap() }
        }

    /** Follows the [saved] computers; one whose address changed gets a new connection. O(n) in their number. */
    suspend fun update(saved: List<Computer>) {
        val before = entries.value.orEmpty()
        val after = saved.associate { computer ->
            val known = before[computer.id]?.takeIf { it.address == computer.address }
            computer.id to (known ?: Entry(computer.address, open(computer)))
        }
        entries.value = after
        before.filter { (id, entry) -> after[id] !== entry }
            .values.forEach { it.connection.stop(ConnectionEvent.Closed) }
    }
}
