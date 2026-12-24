package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.core.computer.CardsFinding
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.host.approval.CardsState
import com.vibeskoding.familiar.host.approval.HookPackages
import kotlinx.coroutines.flow.first

/** Asks whether the approval cards of a computer can reach this phone. It installs nothing. */
public fun interface CardsLook {
    public suspend fun look(computerId: Long): CardsFinding

    public companion object {
        /** Looks at the computer now through [packages]. A look that fails says that nothing could be read. */
        public fun over(packages: () -> HookPackages): CardsLook = CardsLook { computerId ->
            val hooks = packages()
            when (hooks.check(computerId)) {
                is Outcome.Failure -> CardsFinding.NotChecked
                is Outcome.Success -> cardsFindingOf(hooks.state(computerId).first())
            }
        }
    }
}

/** What a state of the hook files means for the check-up. Files of an older app still work. O(1). */
internal fun cardsFindingOf(state: CardsState): CardsFinding = when (state) {
    CardsState.Watching, CardsState.Outdated -> CardsFinding.Watching

    is CardsState.Off -> if (state.declined) CardsFinding.Declined else CardsFinding.Off

    CardsState.AppTooOld, CardsState.Changed, is CardsState.NewPhones -> CardsFinding.NeedsAttention

    // No card can come from an old command. Files that are there still want the person, who can remove them.
    is CardsState.CliTooOld -> if (state.installed) CardsFinding.NeedsAttention else CardsFinding.Off

    CardsState.NotChecked -> CardsFinding.NotChecked
}
