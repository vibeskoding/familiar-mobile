package com.vibeskoding.familiar.app.data.computer

import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.flatMap
import com.vibeskoding.familiar.core.result.fold
import com.vibeskoding.familiar.host.computer.AddComputerError
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.text.Normalizer
import java.util.Locale

/** Rows per page of the computer list; the list itself has no limit. */
private const val PAGE_SIZE = 100L

/** The accent of a computer until the user can choose one (US-001.6). */
private const val DEFAULT_ACCENT = 0L

private const val MISSING = "the computer was removed"

private val OTHER_KEY = RepositoryError.Unavailable("another key is pinned")

/** How a change of a saved computer ended. */
private enum class Change { Done, LabelTaken, Missing }

/** The computers in the local store (pattern: Repository). [now] is the clock, in milliseconds since the epoch. */
internal class SqlComputerRepository(private val store: LocalStore, private val now: () -> Long) : ComputerRepository {
    /** Counts the writes, so that every collector of [computers] reads again after one. */
    private val writes = MutableStateFlow(0L)

    override fun computers(): Flow<Outcome<List<Computer>, RepositoryError>> = writes.map { store.use(::readAll) }

    override suspend fun add(computer: NewComputer): Outcome<Computer, AddComputerError> = store.use { database ->
        database.transactionWithResult {
            if (isTaken(database, computer.label, by = null)) null else insert(database, computer, now())
        }
    }.fold(
        onSuccess = { added ->
            written()
            added?.let { Outcome.Success(it) } ?: Outcome.Failure(AddComputerError.LabelTaken)
        },
        onFailure = { Outcome.Failure(AddComputerError.Storage(it)) },
    )

    override suspend fun update(computer: Computer): Outcome<Unit, AddComputerError> = store.use { database ->
        database.transactionWithResult {
            when {
                isTaken(database, computer.label, by = computer.id) -> Change.LabelTaken
                write(database, computer) -> Change.Done
                else -> Change.Missing
            }
        }
    }.fold(
        onSuccess = { change ->
            written()
            when (change) {
                Change.Done -> Outcome.Success(Unit)
                Change.LabelTaken -> Outcome.Failure(AddComputerError.LabelTaken)
                Change.Missing -> Outcome.Failure(AddComputerError.Storage(RepositoryError.Unavailable(MISSING)))
            }
        },
        onFailure = { Outcome.Failure(AddComputerError.Storage(it)) },
    )

    override suspend fun remove(id: Long): Outcome<Unit, RepositoryError> = store.use { database ->
        database.computerQueries.deleteComputer(id)
        Unit
    }.also { written() }

    override suspend fun pinnedKey(id: Long): Outcome<HostKey?, RepositoryError> =
        store.use { database -> pinnedIn(database, id) }

    override suspend fun pin(id: Long, key: HostKey): Outcome<Unit, RepositoryError> = store.use { database ->
        database.transactionWithResult {
            val pinned = pinnedIn(database, id)
            if (pinned == null) database.computerQueries.pinHostKey(id, key.type, key.blob, now())
            pinned == null || pinned == key
        }
    }.flatMap { accepted ->
        if (accepted) Outcome.Success(Unit) else Outcome.Failure(OTHER_KEY)
    }

    /** The check and the write are one transaction, so a key that was pinned meanwhile is never overwritten. */
    override suspend fun replacePin(id: Long, pinned: HostKey, offered: HostKey): Outcome<Unit, RepositoryError> =
        store.use { database ->
            database.transactionWithResult {
                val isSame = pinnedIn(database, id) == pinned
                if (isSame) database.computerQueries.replaceHostKey(offered.type, offered.blob, now(), id)
                isSame
            }
        }.flatMap { replaced ->
            if (replaced) Outcome.Success(Unit) else Outcome.Failure(OTHER_KEY)
        }

    private fun written() = writes.update { it + 1 }
}

private fun pinnedIn(database: FamiliarDatabase, id: Long): HostKey? =
    database.computerQueries.pinnedHostKey(id).executeAsOneOrNull()?.let { HostKey(it.key_type, it.public_key) }

/** Whether a computer other than the one with the id [by] has this name in any case; O(n) for n computers. */
private fun isTaken(database: FamiliarDatabase, label: String, by: Long?): Boolean =
    readAll(database).any { it.id != by && foldCase(it.label) == foldCase(label) }

/** Stores the name and the address of [computer]; false when it was removed. Its accent stays. */
private fun write(database: FamiliarDatabase, computer: Computer): Boolean = with(database.computerQueries) {
    val saved = computerById(computer.id).executeAsOneOrNull()
    val address = computer.address
    saved?.let {
        updateComputer(computer.label, address.host, address.port.toLong(), address.username, it.accent, it.id)
    }
    saved != null
}

private fun insert(database: FamiliarDatabase, computer: NewComputer, now: Long): Computer? {
    val address = computer.address
    val queries = database.computerQueries
    queries.insertComputer(computer.label, address.host, address.port.toLong(), address.username, DEFAULT_ACCENT, now)
    return queries.computerByLabel(computer.label).executeAsOneOrNull()?.let { Computer(it.id, it.label, address) }
}

/** O(n) time and space for n computers, read in pages. */
private fun readAll(database: FamiliarDatabase): List<Computer> = buildList {
    do {
        val page = database.computerQueries.computersAfter(lastOrNull()?.id ?: 0L, PAGE_SIZE).executeAsList()
        page.mapTo(this) { Computer(it.id, it.label, SshAddress(it.host, it.port.toInt(), it.username)) }
    } while (page.size.toLong() == PAGE_SIZE)
}

/** The unique index folds ASCII only; this folds the rest, so "Ärger" and "ärger" are one name (dec-0003). */
private fun foldCase(label: String): String = Normalizer.normalize(label, Normalizer.Form.NFC).lowercase(Locale.ROOT)
