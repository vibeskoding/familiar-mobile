package com.vibeskoding.familiar.app.presentation.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vibeskoding.familiar.app.presentation.computers.ComputersModel
import com.vibeskoding.familiar.app.presentation.computers.ComputersState
import com.vibeskoding.familiar.app.presentation.computers.PhoneKeyState
import com.vibeskoding.familiar.app.presentation.computers.SaveResult
import com.vibeskoding.familiar.app.presentation.sessions.SessionWatcher
import com.vibeskoding.familiar.app.presentation.sessions.SessionsUi
import com.vibeskoding.familiar.app.presentation.sessions.sessionsUiOf
import com.vibeskoding.familiar.core.computer.Computer
import com.vibeskoding.familiar.core.computer.ComputerForm
import com.vibeskoding.familiar.host.transport.HostKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The state of the whole app: the computers, the sessions of the one on screen, and this phone's key. */
@Immutable
data class HomeUi(val computers: ComputersState, val sessions: SessionsUi?, val phoneKey: PhoneKeyState)

private const val SELECTED = "selected-computer"
private const val NONE_SELECTED = 0L

/**
 * State holder of the app's one screen (pattern: MVVM). The connection lives only while [watch] runs, which the
 * activity ties to being visible; the state itself outlives rotation, folding and the background.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeModel(
    private val computers: ComputersModel,
    private val saved: SavedStateHandle,
    private val watcherOf: (Computer) -> SessionWatcher,
    private val fingerprintOf: (HostKey) -> String,
) : ViewModel() {
    private val listed: StateFlow<ComputersState> =
        computers.state.stateIn(viewModelScope, SharingStarted.Eagerly, ComputersState.Loading)

    private val phoneKey = MutableStateFlow<PhoneKeyState>(PhoneKeyState.Creating)

    /** One watcher per computer on screen: the selected one, else the first. */
    private val watcher: StateFlow<SessionWatcher?> =
        combine(listed, saved.getStateFlow(SELECTED, NONE_SELECTED), ::onScreen)
            .distinctUntilChanged()
            .map { computer -> computer?.let(watcherOf) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val ui: StateFlow<HomeUi> = combine(
        listed,
        watcher.flatMapLatest { current -> current?.state?.map { sessionsUiOf(it, fingerprintOf) } ?: flowOf(null) },
        phoneKey,
        ::HomeUi,
    ).stateIn(viewModelScope, SharingStarted.Eagerly, HomeUi(ComputersState.Loading, null, PhoneKeyState.Creating))

    private fun onScreen(state: ComputersState, selected: Long): Computer? = when (state) {
        is ComputersState.Loaded -> state.computers.find { it.id == selected } ?: state.computers.firstOrNull()
        ComputersState.Loading, is ComputersState.Unavailable -> null
    }

    /** Keeps the list of the computer on screen live until it is cancelled. */
    suspend fun watch(): Unit = watcher.collectLatest { it?.watch() }

    fun select(computer: Computer) {
        saved[SELECTED] = computer.id
    }

    /** Saves a new computer and shows it. */
    suspend fun save(form: ComputerForm): SaveResult =
        computers.save(form).also { if (it is SaveResult.Saved) select(it.computer) }

    fun remove(computer: Computer) {
        viewModelScope.launch { computers.remove(computer) }
    }

    /** Reads the list or connects at once. */
    fun refresh() {
        watcher.value?.nudge()
    }

    /** Trusts the fingerprint on screen. */
    fun trustIdentity() {
        viewModelScope.launch { watcher.value?.trustShownIdentity() }
    }

    /** Makes this phone's public key available in [ui]; the key itself is created at the first call. */
    fun loadPhoneKey() {
        viewModelScope.launch { phoneKey.value = computers.phoneKey() }
    }
}
