package com.vibeskoding.familiar.host.connection

import com.vibeskoding.familiar.core.fsm.FsmState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

/** The means of the phone to keep the process alive, always with a notice the person can see. */
public interface KeepAliveService {
    /** Whether it is up; it also ends without [stop], when the system says so. */
    public val running: Flow<Boolean>

    /** Asks for it. False: the system refuses, because the app is no longer near the screen. */
    public fun start(notice: BackgroundNotice): Boolean

    /** Changes what the person reads. Only while [running]. */
    public fun update(notice: BackgroundNotice)

    /** Ends it. Only while [running]: a service that ends before it came up is an error for Android. */
    public fun stop()
}

/** Life of the service as [KeepAliveControl] drives it. */
public sealed interface KeepAliveState : FsmState {
    public data object Off : KeepAliveState

    /** Asked for with [shown], not up yet. */
    public data class Starting(val shown: BackgroundNotice) : KeepAliveState

    public data class Up(val shown: BackgroundNotice) : KeepAliveState

    /** Told to end, still up. */
    public data object Stopping : KeepAliveState

    /** The system refused or ended it. A start from the background is refused, so it waits until none is needed. */
    public data object GivenUp : KeepAliveState
}

/** Runs [service] exactly while there is a notice to show. */
public class KeepAliveControl(private val service: KeepAliveService) {
    private val mutableState = MutableStateFlow<KeepAliveState>(KeepAliveState.Off)

    public val state: StateFlow<KeepAliveState> = mutableState

    /** Follows [wanted], null for no service, until it is cancelled. */
    public suspend fun run(wanted: Flow<BackgroundNotice?>): Unit =
        combine(wanted, service.running, ::Pair).collect { (notice, running) ->
            mutableState.value = next(mutableState.value, notice, running)
        }

    private fun next(state: KeepAliveState, notice: BackgroundNotice?, running: Boolean): KeepAliveState =
        when (state) {
            KeepAliveState.Off -> if (notice == null) state else started(notice)
            is KeepAliveState.Starting -> if (running) shown(state.shown, notice) else state
            is KeepAliveState.Up -> if (running) shown(state.shown, notice) else ended(notice)
            KeepAliveState.Stopping -> if (running) state else next(KeepAliveState.Off, notice, running = false)
            KeepAliveState.GivenUp -> ended(notice)
        }

    private fun started(notice: BackgroundNotice): KeepAliveState =
        if (service.start(notice)) KeepAliveState.Starting(notice) else KeepAliveState.GivenUp

    private fun shown(before: BackgroundNotice, notice: BackgroundNotice?): KeepAliveState {
        if (notice == null) {
            service.stop()
            return KeepAliveState.Stopping
        }
        if (notice != before) service.update(notice)
        return KeepAliveState.Up(notice)
    }

    private fun ended(notice: BackgroundNotice?): KeepAliveState =
        if (notice == null) KeepAliveState.Off else KeepAliveState.GivenUp
}
