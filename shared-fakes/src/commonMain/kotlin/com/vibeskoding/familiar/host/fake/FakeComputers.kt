package com.vibeskoding.familiar.host.fake

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.computer.AddComputerError
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** The computers in memory; [addError] is the answer to every [add] while it is set. */
public class FakeComputers(vararg computers: Computer, private val addError: AddComputerError? = null) :
    ComputerRepository {
    /** What [computers] emits. */
    public val stored: MutableStateFlow<Outcome<List<Computer>, RepositoryError>> =
        MutableStateFlow<Outcome<List<Computer>, RepositoryError>>(Outcome.Success(computers.toList()))

    /** The pinned key of each computer by its id. */
    public val pinned: MutableMap<Long, HostKey> = mutableMapOf<Long, HostKey>()

    private fun current(): List<Computer> = (stored.value as? Outcome.Success)?.value.orEmpty()

    override fun computers(): Flow<Outcome<List<Computer>, RepositoryError>> = stored

    override suspend fun add(computer: NewComputer): Outcome<Computer, AddComputerError> {
        addError?.let { return Outcome.Failure(it) }
        val added = Computer((current().maxOfOrNull { it.id } ?: 0L) + 1, computer.label, computer.address)
        stored.value = Outcome.Success(current() + added)
        return Outcome.Success(added)
    }

    override suspend fun remove(id: Long): Outcome<Unit, RepositoryError> {
        stored.value = Outcome.Success(current().filterNot { it.id == id })
        return Outcome.Success(Unit)
    }

    override suspend fun pinnedKey(id: Long): Outcome<HostKey?, RepositoryError> = Outcome.Success(pinned[id])

    override suspend fun pin(id: Long, key: HostKey): Outcome<Unit, RepositoryError> {
        pinned[id] = key
        return Outcome.Success(Unit)
    }
}
