package com.vibeskoding.familiar.app.data.computer

import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.support.TestStore
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.NewComputer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.errorOrNull
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.AddComputerError
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.nio.ByteBuffer
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class SqlComputerRepositoryTest {
    private val store = TestStore.inMemory()

    @AfterTest
    fun close() = store.close()

    private fun TestScope.repository() = SqlComputerRepository(
        LocalStore(StandardTestDispatcher(testScheduler)) { Outcome.Success(store.database) },
    ) { 5L }

    private fun computer(label: String) = NewComputer(label, SshAddress("studio", 2222, "user"))

    private suspend fun SqlComputerRepository.added(label: String): Computer =
        assertIs<Outcome.Success<Computer>>(add(computer(label))).value

    private suspend fun SqlComputerRepository.listed(): List<Computer> = computers().first().getOrNull().orEmpty()

    private fun hostKey(type: String, vararg rest: Byte): HostKey {
        val name = type.encodeToByteArray()
        val blob = ByteBuffer.allocate(Int.SIZE_BYTES + name.size + rest.size).putInt(name.size).put(name).put(rest)
        return HostKey(type, blob.array())
    }

    @Test
    fun whatIsAddedIsListedAgain() = runTest {
        val repository = repository()
        val labels = listOf("Workstation", "\u0645\u0643\u062a\u0628", "\uD83D\uDC4B studio")
        val added = labels.map { repository.added(it) }
        assertEquals(labels, added.map { it.label })
        assertEquals(added, repository.listed())
        assertEquals(SshAddress("studio", 2222, "user"), repository.listed().first().address)
    }

    @Test
    fun aNameIsTakenInAnyCase() = runTest {
        val repository = repository()
        repository.added("\u00c4rger")
        for (label in listOf("\u00c4rger", "\u00e4RGER", "a\u0308rger")) {
            assertEquals(AddComputerError.LabelTaken, repository.add(computer(label)).errorOrNull())
        }
        assertEquals("Arger", repository.added("Arger").label)
        assertEquals(2, repository.listed().size)
    }

    @Test
    fun moreThanOnePageIsListed() = runTest {
        val repository = repository()
        repeat(100) { repository.added("pc-$it") }
        assertEquals(100, repository.listed().size)
        repository.added("pc-100")
        assertEquals(List(101) { "pc-$it" }, repository.listed().map { it.label })
    }

    @Test
    fun everyChangeReachesACollector() = runTest {
        val repository = repository()
        val sizes = mutableListOf<Int?>()
        val job = repository.computers().onEach { sizes += it.getOrNull()?.size }.launchIn(this)
        runCurrent()
        val added = repository.added("a")
        runCurrent()
        repository.remove(added.id)
        runCurrent()
        job.cancel()
        assertEquals(listOf<Int?>(0, 1, 0), sizes)
    }

    @Test
    fun aPinnedKeyIsNeverReplaced() = runTest {
        val repository = repository()
        val id = repository.added("a").id
        val key = hostKey("ssh-ed25519", 1, 2)
        assertEquals(Outcome.Success(null), repository.pinnedKey(id))
        assertEquals(Outcome.Success(Unit), repository.pin(id, key))
        assertEquals(Outcome.Success(Unit), repository.pin(id, key))
        assertIs<RepositoryError.Unavailable>(repository.pin(id, hostKey("ssh-ed25519", 1, 3)).errorOrNull())
        assertEquals(Outcome.Success(key), repository.pinnedKey(id))
    }

    @Test
    fun aRemovedComputerLosesItsPinnedKey() = runTest {
        val repository = repository()
        val id = repository.added("a").id
        repository.pin(id, hostKey("ssh-ed25519", 1))
        assertEquals(Outcome.Success(Unit), repository.remove(id))
        assertEquals(Outcome.Success(null), repository.pinnedKey(id))
        assertEquals(Outcome.Success(null), repository.pinnedKey(repository.added("a").id))
    }

    @Test
    fun aStoreThatDoesNotOpenIsAnError() = runTest {
        val cause = RepositoryError.Unavailable("newer")
        val unopened = LocalStore(StandardTestDispatcher(testScheduler)) { Outcome.Failure(cause) }
        val repository = SqlComputerRepository(unopened) { 0L }
        assertEquals(cause, repository.computers().first().errorOrNull())
        assertEquals(AddComputerError.Storage(cause), repository.add(computer("a")).errorOrNull())
    }
}
