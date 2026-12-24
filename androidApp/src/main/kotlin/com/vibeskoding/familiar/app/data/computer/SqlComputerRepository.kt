package com.vibeskoding.familiar.app.data.computer

import android.database.SQLException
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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale

/** Rows per page of the computer list; the list itself has no limit. */
private const val PAGE_SIZE = 100L

/** The accent of a computer until the user can choose one (US-001.6). */
private const val DEFAULT_ACCENT = 0L

/** Gives the open store; it is asked on the I/O dispatcher, because the first call opens the file. */
internal fun interface StoreProvider {
    fun open(): Outcome<FamiliarDatabase, RepositoryError>
}

/** The computers in the local store (pattern: Repository). [now] is the clock, in milliseconds since the epoch. */
internal class SqlComputerRepository(
    private val store: StoreProvider,
    private val io: CoroutineDispatcher,
    private val now: () -> Long,
) : ComputerRepository {
    /** Counts the writes, so that every collector of [computers] reads again after one. */
    private val writes = MutableStateFlow(0L)

    override fun computers(): Flow<Outcome<List<Computer>, RepositoryError>> = writes.map { inStore(::readAll) }

    override suspend fun add(computer: NewComputer): Outcome<Computer, AddComputerError> = inStore { database ->
        database.transactionWithResult {
            val taken = readAll(database).any { foldCase(it.label) == foldCase(computer.label) }
            if (taken) null else insert(database, computer)
        }
    }.fold(
        onSuccess = { added ->
            written()
            added?.let { Outcome.Success(it) } ?: Outcome.Failure(AddComputerError.LabelTaken)
        },
        onFailure = { Outcome.Failure(AddComputerError.Storage(it)) },
    )

    override suspend fun remove(id: Long): Outcome<Unit, RepositoryError> = inStore { database ->
        database.computerQueries.deleteComputer(id)
        Unit
    }.also { written() }

    override suspend fun pinnedKey(id: Long): Outcome<HostKey?, RepositoryError> =
        inStore { database -> pinnedIn(database, id) }

    override suspend fun pin(id: Long, key: HostKey): Outcome<Unit, RepositoryError> = inStore { database ->
        database.transactionWithResult {
            val pinned = pinnedIn(database, id)
            if (pinned == null) database.computerQueries.pinHostKey(id, key.type, key.blob, now())
            pinned == null || pinned == key
        }
    }.flatMap { accepted ->
        if (accepted) Outcome.Success(Unit) else Outcome.Failure(RepositoryError.Unavailable("another key is pinned"))
    }

    private fun written() = writes.update { it + 1 }

    private fun pinnedIn(database: FamiliarDatabase, id: Long): HostKey? =
        database.computerQueries.pinnedHostKey(id).executeAsOneOrNull()?.let { HostKey(it.key_type, it.public_key) }

    private fun insert(database: FamiliarDatabase, computer: NewComputer): Computer? = with(database.computerQueries) {
        val address = computer.address
        insertComputer(computer.label, address.host, address.port.toLong(), address.username, DEFAULT_ACCENT, now())
        computerByLabel(computer.label).executeAsOneOrNull()?.let { Computer(it.id, it.label, address) }
    }

    /** O(n) time and space for n computers, read in pages. */
    private fun readAll(database: FamiliarDatabase): List<Computer> = buildList {
        do {
            val page = database.computerQueries.computersAfter(lastOrNull()?.id ?: 0L, PAGE_SIZE).executeAsList()
            page.mapTo(this) { Computer(it.id, it.label, SshAddress(it.host, it.port.toInt(), it.username)) }
        } while (page.size.toLong() == PAGE_SIZE)
    }

    /** The unique index folds ASCII only; this folds the rest, so "Ärger" and "ärger" are one name (dec-0003). */
    private fun foldCase(label: String): String =
        Normalizer.normalize(label, Normalizer.Form.NFC).lowercase(Locale.ROOT)

    private suspend fun <T> inStore(work: (FamiliarDatabase) -> T): Outcome<T, RepositoryError> = withContext(io) {
        try {
            store.open().flatMap { Outcome.Success(work(it)) }
        } catch (failed: SQLException) {
            Outcome.Failure(RepositoryError.Unavailable(failed.javaClass.simpleName))
        }
    }
}
