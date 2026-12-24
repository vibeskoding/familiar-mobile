package com.vibeskoding.familiar.app.support

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.connection.FollowUse
import com.vibeskoding.familiar.host.connection.HostLink
import com.vibeskoding.familiar.host.fake.FakeConnections
import com.vibeskoding.familiar.host.fake.FakeLink
import com.vibeskoding.familiar.host.fake.FakeRemoteFiles
import com.vibeskoding.familiar.host.files.FileError
import com.vibeskoding.familiar.host.files.RemoteFiles
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update

const val COMPUTER: Long = 1L

/**
 * A computer in memory with the transcript of one session. A followed script sees every change of the file until
 * [cut] breaks the connection, which is back at once.
 */
class TestComputer(id: String = "s1") {
    private data class Seen(val change: Int = 0, val connection: Int = 0)

    private val seen = MutableStateFlow(Seen())
    private val contents = mutableMapOf<String, ByteArray>()
    private val listing get() = contents.entries.lastOrNull()

    val session: SessionRef = SessionRef(COMPUTER, checkNotNull(SessionId.parse(id).getOrNull()))
    val connections: FakeConnections = FakeConnections()

    /** The computer's number of the file; a replaced file gets another one. */
    var file: Int = 1

    /** While `false`, every read of a file waits. */
    val reading: MutableStateFlow<Boolean> = MutableStateFlow(true)

    /** Followed scripts that run now. */
    var following: Int = 0
        private set

    private val link = object : HostLink by FakeLink() {
        override val files: RemoteFiles = object : RemoteFiles by FakeRemoteFiles(contents) {
            private val real = FakeRemoteFiles(contents)

            override suspend fun read(path: String, offset: Long, length: Int): Outcome<ByteArray, FileError> {
                reading.first { it }
                return real.read(path, offset, length)
            }
        }

        override fun follow(script: String, use: FollowUse): Flow<Outcome<String, HostError>> {
            val connection = seen.value.connection
            return seen.transformWhile { now ->
                val isAlive = now.connection == connection
                emit(if (isAlive) Outcome.Success(line()) else Outcome.Failure(HostError.NotConnected))
                isAlive
            }.onStart { following++ }.onCompletion { following-- }
        }
    }

    private fun line(): String =
        listing?.let { (path, bytes) -> "$file -rw------- 1 1000 1000 ${bytes.size} Dec 24 22:11 $path" }.orEmpty()

    fun connect() {
        connections.links[COMPUTER] = link
        connections.current.value = mapOf(COMPUTER to ConnectionState.Online(0L))
    }

    fun disconnect() {
        connections.links.clear()
        connections.current.value = mapOf(COMPUTER to ConnectionState.Idle)
        cut()
    }

    fun cut() = seen.update { it.copy(connection = it.connection + 1) }

    /** The transcript is exactly [lines] at [path] and nowhere else. */
    fun write(vararg lines: String, path: String = PATH) {
        contents.clear()
        contents[path] = textOf(lines)
        changed()
    }

    fun append(bytes: ByteArray) {
        contents[PATH] = (contents[PATH] ?: ByteArray(0)) + bytes
        changed()
    }

    fun append(vararg lines: String) = append(textOf(lines))

    private fun changed() = seen.update { it.copy(change = it.change + 1) }

    private fun textOf(lines: Array<out String>) = lines.joinToString("") { "$it\n" }.encodeToByteArray()

    companion object {
        const val PATH: String = "/home/u/projects/p/s1.jsonl"

        fun prompt(text: String): String = """{"type":"user","message":{"content":"$text"}}"""

        fun reply(text: String): String =
            """{"type":"assistant","message":{"stop_reason":"end_turn","content":[{"type":"text","text":"$text"}]}}"""
    }
}
