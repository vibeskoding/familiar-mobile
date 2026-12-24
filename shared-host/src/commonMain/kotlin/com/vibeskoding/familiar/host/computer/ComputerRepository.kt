package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.flow.Flow

/** Why a computer was not added. */
public sealed interface AddComputerError {
    /** Another computer already has this name, in this or another case (US-001.4). */
    public data object LabelTaken : AddComputerError

    /** The store failed. */
    public data class Storage(val cause: RepositoryError) : AddComputerError
}

/** The computers the user added and the identity pinned for each. */
public interface ComputerRepository {
    /** All computers in the order they were added: now, and after every change made through this repository. */
    public fun computers(): Flow<Outcome<List<Computer>, RepositoryError>>

    /** Saves [computer] and returns it with its id. */
    public suspend fun add(computer: NewComputer): Outcome<Computer, AddComputerError>

    /** Removes the computer and its pinned key from the phone; nothing on the computer changes. */
    public suspend fun remove(id: Long): Outcome<Unit, RepositoryError>

    /** The pinned host key, or `null` while the user has not verified this computer. */
    public suspend fun pinnedKey(id: Long): Outcome<HostKey?, RepositoryError>

    /** Pins [key] for a computer that has none; a pinned key is never replaced (US-006). */
    public suspend fun pin(id: Long, key: HostKey): Outcome<Unit, RepositoryError>
}
