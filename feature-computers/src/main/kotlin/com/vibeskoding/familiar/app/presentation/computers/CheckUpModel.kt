package com.vibeskoding.familiar.app.presentation.computers

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.computer.CheckRow
import com.vibeskoding.familiar.core.computer.checkRows
import com.vibeskoding.familiar.core.computer.isFinished
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.host.computer.CheckUp
import com.vibeskoding.familiar.host.computer.CliProfiles
import com.vibeskoding.familiar.host.session.BackgroundChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** The rows of one check-up as far as it got. */
@Immutable
data class CheckUpUi(val rows: List<CheckRow>, val isFinished: Boolean)

/** Runs the check-up of a computer and keeps the path the person typed for its command (US-011). */
class CheckUpModel(
    private val checkUp: CheckUp,
    private val profiles: CliProfiles,
    private val background: BackgroundChoice,
) {
    /** Whether the person keeps background sessions off for this computer, so its list explains it no more. */
    fun keptOff(computerId: Long): Flow<Boolean> = background.accepted().map { computerId in it }.distinctUntilChanged()

    /** The person wants the list of sessions to explain it again (US-228.3). */
    suspend fun setUpBackground(computerId: Long): Unit = background.reconsider(computerId)

    /** Looks at the computer [computerId] once; every collection looks again. */
    fun run(computerId: Long): Flow<CheckUpUi> = checkUp.run(computerId).map { found ->
        val rows = checkRows(found)
        CheckUpUi(rows, rows.isFinished)
    }

    suspend fun chosenPath(computerId: Long): String = profiles.chosenPath(computerId).first().orEmpty()

    /** Uses [path] for the command of this computer; a blank one goes back to the search. `false`: not stored. */
    suspend fun choose(computerId: Long, path: String): Boolean = profiles.choose(computerId, path).getOrNull() != null
}
