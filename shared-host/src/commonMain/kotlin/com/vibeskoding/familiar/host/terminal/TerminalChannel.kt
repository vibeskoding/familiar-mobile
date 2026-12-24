package com.vibeskoding.familiar.host.terminal

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import kotlinx.coroutines.flow.Flow

/** Size of a terminal in character cells. */
public data class TerminalSize(val columns: Int, val rows: Int)

/** One pseudo-terminal on the computer. Closing it detaches; it never stops the session behind it. */
public interface TerminalChannel {
    /** Raw output bytes; one collector. It completes when the remote side ends. The bytes are untrusted. */
    public val output: Flow<ByteArray>

    /** Writes [bytes] as if typed. Only encoded, filtered input reaches this call. */
    public suspend fun write(bytes: ByteArray): Outcome<Unit, HostError>

    /** Tells the computer the new [size]. */
    public suspend fun resize(size: TerminalSize): Outcome<Unit, HostError>

    /** Detaches; safe to call twice. */
    public suspend fun close()
}
