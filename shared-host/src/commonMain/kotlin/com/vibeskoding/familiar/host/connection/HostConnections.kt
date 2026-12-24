package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.agent.HostError
import kotlinx.coroutines.flow.Flow

/** The connection manager: one connection for each saved computer, restored by itself. */
public interface HostConnections {
    /** The state of every saved computer by its id; emits now and after every change. */
    public fun states(): Flow<Map<Long, ConnectionState>>

    /**
     * The live connection to [computerId], connecting first when needed. It fails at once with
     * [HostError.NotConnected] when automatic tries have stopped.
     */
    public suspend fun link(computerId: Long): Outcome<HostLink, HostError>

    /** The person asked to try again now. */
    public suspend fun retry(computerId: Long)

    /** Ends the connection until the person or a screen asks for it again. */
    public suspend fun disconnect(computerId: Long)
}
