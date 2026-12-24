package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.computer.SshAddress
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.flow.Flow
import kotlin.time.Duration

/** A [HostLink] as its owner, the connection manager, sees it. */
public interface OwnedLink : HostLink {
    /** Waits until the connection ended, whichever side ended it. */
    public suspend fun awaitEnd()

    /** Whether the computer still answers [within] the given time. */
    public suspend fun answers(within: Duration): Boolean
}

/** Opens links; the rules of [com.vibeskoding.familiar.host.transport.HostConnector.connect] hold. */
public fun interface LinkConnector {
    public suspend fun connect(address: SshAddress, pinned: HostKey?): Outcome<OwnedLink, ConnectError>
}

/** The network the phone uses now. */
public fun interface NetworkWatch {
    /** An id of the default network, or `null` without one: now, and after every change. */
    public fun defaultNetwork(): Flow<String?>
}
