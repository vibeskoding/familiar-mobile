package com.vibeskoding.familiar.app.presentation.computers

import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.computer.AddComputerError
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.HostKey

/** The fake store with the changes the store of the phone can make: another name, another pinned key. */
internal class EditableComputers(private val fake: FakeComputers) : ComputerRepository by fake {
    override suspend fun update(computer: Computer): Outcome<Unit, AddComputerError> {
        val all = (fake.stored.value as? Outcome.Success)?.value.orEmpty()
        if (all.any { it.id != computer.id && it.label.equals(computer.label, ignoreCase = true) }) {
            return Outcome.Failure(AddComputerError.LabelTaken)
        }
        fake.stored.value = Outcome.Success(all.map { if (it.id == computer.id) computer else it })
        return Outcome.Success(Unit)
    }

    override suspend fun replacePin(id: Long, pinned: HostKey, offered: HostKey): Outcome<Unit, RepositoryError> {
        if (fake.pinned[id] != pinned) return Outcome.Failure(RepositoryError.Unavailable("another key is saved"))
        fake.pinned[id] = offered
        return Outcome.Success(Unit)
    }
}
