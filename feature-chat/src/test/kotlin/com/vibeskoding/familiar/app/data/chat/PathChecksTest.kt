package com.vibeskoding.familiar.app.data.chat

import com.vibeskoding.familiar.core.render.PathKind
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.fake.FakeRemoteFiles
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteEntry
import com.vibeskoding.familiar.host.files.RemoteFiles
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

private const val PROJECT = "/home/rin/shop"

@OptIn(ExperimentalCoroutinesApi::class)
class PathChecksTest {
    private val asked = mutableListOf<String>()
    private var isDown = false
    private var isConnected = true

    private val computer = object : RemoteFiles by FakeRemoteFiles() {
        private val real = FakeRemoteFiles(mutableMapOf("$PROJECT/src/a.kt" to ByteArray(1)))

        override suspend fun stat(path: String): Outcome<RemoteEntry, FileError> {
            asked += path
            return if (isDown) Outcome.Failure(FileError.Host(HostError.NotConnected)) else real.stat(path)
        }
    }

    private fun TestScope.checks(project: () -> String? = { PROJECT }) =
        PathChecks({ computer.takeIf { isConnected } }, project, this)

    @Test
    fun onlyWhatIsThereIsFoundAndEachIsAskedOnce() = runTest {
        val checks = checks()

        checks.check(listOf("src/a.kt", "src/gone.kt", "src/a.kt"))
        advanceUntilIdle()
        checks.check(listOf("src/a.kt", "src/gone.kt"))
        advanceUntilIdle()

        assertEquals(mapOf("src/a.kt" to PathKind.File), checks.found.value)
        assertEquals(listOf("$PROJECT/src/a.kt", "$PROJECT/src/gone.kt"), asked)
    }

    @Test
    fun whatCouldNotBeAskedIsAskedAgain() = runTest {
        val checks = checks()

        isConnected = false
        checks.check(listOf("src/a.kt"))
        advanceUntilIdle()
        isConnected = true
        isDown = true
        checks.check(listOf("src/a.kt"))
        advanceUntilIdle()
        isDown = false
        checks.check(listOf("src/a.kt"))
        advanceUntilIdle()

        assertEquals(mapOf("src/a.kt" to PathKind.File), checks.found.value)
    }

    @Test
    fun aRelativePathWaitsForTheFolderOfTheProject() = runTest {
        var project: String? = null
        val checks = checks { project }

        checks.check(listOf("src/a.kt", "src/h\u202eidden.kt"))
        advanceUntilIdle()
        project = PROJECT
        checks.check(listOf("src/a.kt", "src/h\u202eidden.kt"))
        advanceUntilIdle()

        assertEquals(listOf("$PROJECT/src/a.kt"), asked)
    }

    @Test
    fun aLongReplyOfPathsIsAnsweredWhole() = runTest {
        val checks = checks()
        val paths = (0..100).map { "src/$it.kt" } + "src/a.kt"

        checks.check(paths)
        advanceUntilIdle()

        assertEquals(paths.size, asked.size)
        assertEquals(setOf("src/a.kt"), checks.found.value.keys)
    }

    @Test
    fun openingLooksAgainAndReadsTheLine() = runTest {
        val checks = checks()

        assertEquals(PathAnswer.There("$PROJECT/src/a.kt", PathKind.File, 12), checks.look("src/a.kt:12"))
        assertEquals(PathAnswer.Gone, checks.look("src/gone.kt"))
        assertEquals(PathAnswer.Gone, checks.look("https://example.com/a.kt"))
        isDown = true
        assertEquals(PathAnswer.Unreachable, checks.look("src/a.kt"))
        isConnected = false
        assertEquals(PathAnswer.Unreachable, checks.look("src/a.kt"))
    }
}
