package com.vibeskoding.familiar.app.presentation.computers

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerField
import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.core.computer.FieldProblem
import com.vibeskoding.familiar.core.computer.limitedKeyLine
import com.vibeskoding.familiar.core.computer.validateComputer
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.fold
import com.vibeskoding.familiar.host.computer.AddComputerError
import com.vibeskoding.familiar.host.computer.ComputerRepository
import com.vibeskoding.familiar.host.repository.RepositoryError
import com.vibeskoding.familiar.host.transport.PhoneKeys
import com.vibeskoding.familiar.host.transport.PhonePublicKey
import com.vibeskoding.familiar.host.transport.installKeyCommand
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** The computers of this phone, as a screen needs them. */
sealed interface ComputersState {
    data object Loading : ComputersState

    /** The store could not be opened or read. */
    data class Unavailable(val cause: RepositoryError) : ComputersState

    data class Loaded(val computers: List<Computer>) : ComputersState
}

/** What came of saving the form. */
sealed interface SaveResult {
    data class Saved(val computer: Computer) : SaveResult

    /** At least one field is wrong. */
    data class Invalid(val problems: Map<ComputerField, FieldProblem>) : SaveResult

    data object LabelTaken : SaveResult

    data object StorageFailed : SaveResult
}

/** This phone's key, ready to be allowed on a computer. */
@Immutable
sealed interface PhoneKeyState {
    data object Creating : PhoneKeyState

    data class Ready(val line: String, val command: String) : PhoneKeyState

    data object Unavailable : PhoneKeyState
}

/** The same key, let in only from Tailscale and from [networks] (US-003.3). */
internal fun PhoneKeyState.Ready.limitedTo(networks: List<String>): PhoneKeyState.Ready {
    val limited = PhonePublicKey(limitedKeyLine(line, networks))
    return PhoneKeyState.Ready(limited.authorizedKeysLine, installKeyCommand(limited))
}

/** Adds, lists and removes computers, and gives this phone's public key. */
class ComputersModel(
    private val repository: ComputerRepository,
    private val keys: PhoneKeys,
    /** Removes what other parts keep on the phone about a computer that is gone. */
    private val forgotten: suspend (Long) -> Unit = {},
) {
    /** The computers now and after every change. */
    val state: Flow<ComputersState> = repository.computers().map { read ->
        read.fold(onSuccess = { ComputersState.Loaded(it) }, onFailure = { ComputersState.Unavailable(it) })
    }

    /** Checks [form] and saves it. */
    suspend fun save(form: ComputerForm): SaveResult = when (val checked = validateComputer(form)) {
        is Outcome.Failure -> SaveResult.Invalid(checked.error.byField)

        is Outcome.Success -> repository.add(checked.value).fold(
            onSuccess = { SaveResult.Saved(it) },
            onFailure = ::resultOf,
        )
    }

    /** Gives [computer] another name; every screen follows the store, so it shows at once (US-009.1). */
    suspend fun rename(computer: Computer, label: String): SaveResult {
        val typed = with(computer.address) { ComputerForm(label, host, port.toString(), username) }
        return when (val checked = validateComputer(typed)) {
            is Outcome.Failure -> SaveResult.Invalid(checked.error.byField)

            is Outcome.Success -> {
                val renamed = computer.copy(label = checked.value.label)
                repository.update(renamed).fold(onSuccess = { SaveResult.Saved(renamed) }, onFailure = ::resultOf)
            }
        }
    }

    private fun resultOf(error: AddComputerError): SaveResult = when (error) {
        AddComputerError.LabelTaken -> SaveResult.LabelTaken
        is AddComputerError.Storage -> SaveResult.StorageFailed
    }

    /** Forgets the computer on this phone, with all that is kept about it. */
    suspend fun remove(computerId: Long): Outcome<Unit, RepositoryError> =
        repository.remove(computerId).also { if (it is Outcome.Success) forgotten(computerId) }

    /** The public key, made on the first call. */
    suspend fun phoneKey(): PhoneKeyState = keys.publicKey().fold(
        onSuccess = { PhoneKeyState.Ready(it.authorizedKeysLine, installKeyCommand(it)) },
        onFailure = { PhoneKeyState.Unavailable },
    )
}
