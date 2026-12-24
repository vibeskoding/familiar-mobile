package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.flow.Flow

/** Why a computer was not added or changed. */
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

    /**
     * Stores the name and the address of the computer with this id (US-009.1); its pinned key stays. A store that
     * cannot do it refuses.
     */
    public suspend fun update(computer: Computer): Outcome<Unit, AddComputerError> =
        Outcome.Failure(AddComputerError.Storage(RepositoryError.Unavailable("a computer cannot be changed")))

    /** Removes the computer and its pinned key from the phone; nothing on the computer changes. */
    public suspend fun remove(id: Long): Outcome<Unit, RepositoryError>

    /** The pinned host key, or `null` while the user has not verified this computer. */
    public suspend fun pinnedKey(id: Long): Outcome<HostKey?, RepositoryError>

    /** Pins [key] for a computer that has none; a pinned key is never replaced (US-006). */
    public suspend fun pin(id: Long, key: HostKey): Outcome<Unit, RepositoryError>

    /**
     * Pins [offered] in the place of [pinned], after the person confirmed it twice (US-006.5). It refuses when another
     * key than [pinned] is stored now, so a stale screen replaces nothing.
     */
    public suspend fun replacePin(id: Long, pinned: HostKey, offered: HostKey): Outcome<Unit, RepositoryError> =
        Outcome.Failure(RepositoryError.Unavailable("a pinned key cannot be replaced"))
}
