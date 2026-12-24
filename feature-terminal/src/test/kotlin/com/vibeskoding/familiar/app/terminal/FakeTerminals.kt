package com.vibeskoding.familiar.app.terminal

import com.vibeskoding.familiar.app.presentation.terminal.PhoneActions
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.terminal.TerminalScreen
import com.vibeskoding.familiar.host.agent.HostError
import com.vibeskoding.familiar.host.terminal.FolderTrust
import com.vibeskoding.familiar.host.terminal.OpenError
import com.vibeskoding.familiar.host.terminal.PlaceTerminal
import com.vibeskoding.familiar.host.terminal.TerminalOpener
import com.vibeskoding.familiar.host.terminal.TerminalPlace
import com.vibeskoding.familiar.host.terminal.TerminalSize
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/** A terminal a test plays the program of. */
internal class FakeTerminal(private val endsByItself: Boolean = true) : PlaceTerminal {
    /** What becomes of the session when its program ends. */
    var isOver = false

    private val printed = Channel<ByteArray>(Channel.UNLIMITED)
    val typed = mutableListOf<String>()
    val sizes = mutableListOf<TerminalSize>()
    var closes = 0

    /** While it is set, a write waits for it, like one on a slow connection. */
    var stall: CompletableDeferred<Unit>? = null

    override val output: Flow<ByteArray> = printed.receiveAsFlow()

    fun prints(text: String) {
        printed.trySend(text.encodeToByteArray())
    }

    fun ends() {
        printed.close()
    }

    override suspend fun hasEnded(): Boolean = endsByItself

    override fun folderTrust(screen: TerminalScreen): FolderTrust = trustOn(screen)

    override fun showsProgram(screen: TerminalScreen): Boolean = showsMoreThanALine(screen)

    override suspend fun isSessionOver(): Boolean = isOver

    override suspend fun write(bytes: ByteArray): Outcome<Unit, HostError> {
        stall?.await()
        typed += bytes.decodeToString()
        return Outcome.Success(Unit)
    }

    override suspend fun resize(size: TerminalSize): Outcome<Unit, HostError> {
        sizes += size
        return Outcome.Success(Unit)
    }

    override suspend fun close() {
        closes++
    }
}

/** The made-up program says "attaching" before it draws; any other text is its screen. */
internal fun showsMoreThanALine(screen: TerminalScreen): Boolean =
    screen.rows.any { it.text.isNotEmpty() && !it.text.startsWith("attaching") }

/** The words of a made-up program; the real screens are read, and tested, by the adapter of the CLI. */
internal fun trustOn(screen: TerminalScreen): FolderTrust {
    val lines = screen.rows.map { it.text }
    return when {
        "READY" in lines -> FolderTrust.Settled
        "TRUST? (y/n)" in lines -> FolderTrust.Asked
        else -> FolderTrust.Unknown
    }
}

/** Answers every call of [open] with the next of [results]. */
internal class FakeOpener(vararg results: Outcome<PlaceTerminal, OpenError>) : TerminalOpener {
    private val left = ArrayDeque(results.toList())
    val opened = mutableListOf<Pair<TerminalPlace, TerminalSize>>()

    override suspend fun open(place: TerminalPlace, size: TerminalSize): Outcome<PlaceTerminal, OpenError> {
        opened += place to size
        return left.removeFirst()
    }
}

internal class FakePhone(var clipboard: String? = null) : PhoneActions {
    val copied = mutableListOf<String>()
    val links = mutableListOf<String>()

    override fun clipboardText(): String? = clipboard

    override fun copy(text: String): Boolean = copied.add(text)

    override fun openLink(address: String): Boolean = links.add(address)
}
