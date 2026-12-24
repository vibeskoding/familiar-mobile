package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.transport.ConnectError
import com.vibeskoding.familiar.host.transport.HostConnector
import kotlinx.coroutines.flow.first

/** Asks a computer whether this phone's key still signs in, over a connection of its own that is closed at once. */
public class KeySignInProbe(private val computers: ComputerRepository, private val connector: HostConnector) {
    /** `null` when it could not be asked: only a refusal by the computer itself counts as a no. */
    public suspend fun stillSignsIn(computerId: Long): Boolean? {
        val address = computers.computers().first().getOrNull()?.find { it.id == computerId }?.address
        val pinned = computers.pinnedKey(computerId).getOrNull()
        if (address == null || pinned == null) return null
        return when (val opened = connector.connect(address, pinned)) {
            is Outcome.Success -> {
                opened.value.close()
                true
            }

            is Outcome.Failure -> false.takeIf { opened.error == ConnectError.SignInRefused }
        }
    }
}
