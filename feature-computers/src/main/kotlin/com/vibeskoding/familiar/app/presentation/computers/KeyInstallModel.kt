package com.vibeskoding.familiar.app.presentation.computers

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.transport.KeyInstallError
import com.vibeskoding.familiar.host.transport.KeyInstaller
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Where the try with the password of one computer stands. */
@Immutable
sealed interface PasswordInstall {
    data object Idle : PasswordInstall

    data object Working : PasswordInstall

    /** The [attempts]th password in a row was refused. */
    data class Refused(val attempts: Int) : PasswordInstall

    /** The computer signs nobody in with a password. */
    data object Off : PasswordInstall

    data object NotReached : PasswordInstall

    data object NotWritten : PasswordInstall
}

/** Allows this phone on a computer with the password, once, and then connects with the key (US-005). */
class KeyInstallModel(
    private val computers: ComputerRepository,
    private val installer: KeyInstaller,
    private val connections: HostConnections,
) {
    private val states = MutableStateFlow<Map<Long, PasswordInstall>>(emptyMap())

    fun state(computerId: Long): Flow<PasswordInstall> =
        states.map { it[computerId] ?: PasswordInstall.Idle }.distinctUntilChanged()

    /** Adds [line] with [password], which is overwritten in any case. A second call while one runs does nothing. */
    suspend fun install(computerId: Long, password: CharArray, line: String) {
        val before = states.value[computerId]
        try {
            if (before == PasswordInstall.Working) return
            set(computerId, PasswordInstall.Working)
            val result = send(computerId, password, line)
            set(computerId, stateAfter(result, before))
            if (result is Outcome.Success) connections.retry(computerId)
        } finally {
            password.fill(Char.MIN_VALUE)
        }
    }

    /** The password goes only to a computer whose identity the person has confirmed (US-005.1). */
    private suspend fun send(computerId: Long, password: CharArray, line: String): Outcome<Unit, KeyInstallError> {
        val computer = computers.computers().first().getOrNull()?.find { it.id == computerId }
        val pinned = computers.pinnedKey(computerId).getOrNull()
        return if (computer == null || pinned == null) {
            Outcome.Failure(KeyInstallError.NotWritten)
        } else {
            installer.install(computer.address, pinned, password, line)
        }
    }

    private fun stateAfter(result: Outcome<Unit, KeyInstallError>, before: PasswordInstall?): PasswordInstall =
        when (result) {
            is Outcome.Success -> PasswordInstall.Idle

            is Outcome.Failure -> when (result.error) {
                KeyInstallError.WrongPassword ->
                    PasswordInstall.Refused(((before as? PasswordInstall.Refused)?.attempts ?: 0) + 1)

                KeyInstallError.PasswordOff -> PasswordInstall.Off

                is KeyInstallError.NotReached -> PasswordInstall.NotReached

                KeyInstallError.NotWritten -> PasswordInstall.NotWritten
            }
        }

    private fun set(computerId: Long, state: PasswordInstall) = states.update { it + (computerId to state) }
}
