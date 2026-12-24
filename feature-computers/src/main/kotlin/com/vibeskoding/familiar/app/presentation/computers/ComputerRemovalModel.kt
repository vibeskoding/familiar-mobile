package com.vibeskoding.familiar.app.presentation.computers

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.KeyRemoval
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.computer.PhoneKeyRemoval
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the person is told after a removal that also touched the computer. */
@Immutable
data class RemovalReport(val computer: String, val result: KeyRemoval) {
    /** The computer stays in the list unless it refuses the key now, so that it can be dealt with there. */
    val isKept: Boolean get() = result != KeyRemoval.Removed
}

/** Removes a computer, and on request first this phone's key from it (US-009). */
class ComputerRemovalModel(private val computers: ComputersModel, private val keyRemoval: PhoneKeyRemoval) {
    private val latest = MutableStateFlow<RemovalReport?>(null)

    val report: StateFlow<RemovalReport?> = latest.asStateFlow()

    /** Forgets [computer] on the phone; nothing on the computer changes. */
    suspend fun remove(computer: Computer) {
        latest.value = null
        computers.remove(computer.id)
    }

    /** Takes the key off [computer] first; the computer is forgotten only when it refuses the key then. */
    suspend fun removeWithKey(computer: Computer) {
        latest.value = null
        val report = RemovalReport(computer.label, keyRemoval.remove(computer.id))
        val forgotten = !report.isKept && computers.remove(computer.id) is Outcome.Success
        latest.value = if (forgotten || report.isKept) report else report.copy(result = KeyRemoval.Failed)
    }

    fun putAway() {
        latest.value = null
    }
}
