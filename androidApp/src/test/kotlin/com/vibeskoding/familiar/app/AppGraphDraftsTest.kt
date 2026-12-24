package com.vibeskoding.familiar.app

import android.content.ContextWrapper
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.host.fake.FakeComputers
import com.vibeskoding.familiar.host.files.Draft
import com.vibeskoding.familiar.host.files.DraftKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** Unsaved edits leave the phone with their computer, although nobody opened an editor since the start. */
class AppGraphDraftsTest {
    @TempDir
    lateinit var storage: File

    private val kept = computer(1L)
    private val removed = computer(2L)
    private val computers = FakeComputers(kept, removed)

    private fun computer(id: Long) = Computer(id, "studio $id", SshAddress("studio", 22, "user"))

    private fun TestScope.newProcess() = AppGraph(
        GraphPlatform(
            backgroundScope,
            computers,
            object : ContextWrapper(null) {
                override fun getFilesDir(): File = storage
            },
        ),
    )

    /** Lists, never walks: a folder that the clean-up removes meanwhile is then empty and no error. */
    private fun computersWithDrafts(): List<String> = File(storage, "drafts").listFiles().orEmpty()
        .flatMap { folder -> folder.listFiles().orEmpty().filter(File::isFile).map { folder.name } }
        .sorted()

    /** The clean-up works on the disk in its own thread, so its end is awaited, at most for a time. */
    private suspend fun awaitDraftsOf(vararg ids: Long, realTime: CoroutineDispatcher = Dispatchers.Default) {
        val expected = ids.map(Long::toString)
        withContext(realTime) {
            withTimeout(10.seconds) { while (computersWithDrafts() != expected) yield() }
        }
        assertEquals(expected, computersWithDrafts())
    }

    private suspend fun AppGraph.editBothComputers() = listOf(kept, removed).forEach {
        startDrafts().keep(DraftKey(it.id, "/p/a.txt"), Draft("text", "digest", 0L))
    }

    @Test
    fun removingAComputerDeletesItsDrafts() = runTest {
        newProcess().editBothComputers()
        awaitDraftsOf(1L, 2L)
        computers.remove(removed.id)
        awaitDraftsOf(1L)
    }

    @Test
    fun draftsThatAComputerLeftBehindGoAtTheNextStart() = runTest {
        File(storage, "drafts/${removed.id}").mkdirs()
        File(storage, "drafts/${removed.id}/old").writeText("text")
        File(storage, "drafts/${kept.id}").mkdirs()
        File(storage, "drafts/${kept.id}/edit").writeText("text")
        computers.remove(removed.id)
        newProcess().startDrafts()
        awaitDraftsOf(1L)
    }
}
