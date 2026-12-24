package com.vibeskoding.familiar.app.computers

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.presentation.computers.CheckUpUi
import com.vibeskoding.familiar.app.ui.computers.CheckActions
import com.vibeskoding.familiar.app.ui.computers.CheckUpList
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import kotlinx.coroutines.launch

/** One check-up that is on screen: its rows, the path in use, and the way to look again. */
internal class CheckUpRun(
    val ui: CheckUpUi?,
    val chosenPath: String,
    val again: () -> Unit,
    val usePath: (String) -> Unit,
)

/**
 * Looks at the computer [id] while this is drawn, and again after [CheckUpRun.again]. Leaving the screen ends the
 * script that runs. [round] 0 does nothing until the first request.
 */
@Composable
internal fun rememberCheckUp(id: Long, ports: ComputersPorts, startAtOnce: Boolean): CheckUpRun {
    var round by rememberSaveable(id) { mutableIntStateOf(if (startAtOnce) 1 else 0) }
    var ui by remember(id) { mutableStateOf<CheckUpUi?>(null) }
    var chosenPath by remember(id) { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(id, round) {
        if (round > 0) {
            chosenPath = ports.checkUp.chosenPath(id)
            ports.checkUp.run(id).collect { ui = it }
        }
    }
    return CheckUpRun(
        ui = ui,
        chosenPath = chosenPath,
        again = { round++ },
        usePath = { path -> scope.launch { if (ports.checkUp.choose(id, path)) round++ } },
    )
}

/**
 * What the page of a computer offers below its connection: the approval cards, "Run check" with its rows (US-011.7),
 * and the way back to the explanation of background sessions that are off (US-228.3). [openCards] leads to the page of
 * the approvals.
 */
@Composable
internal fun ComputerSetUp(id: Long, ports: ComputersPorts, openCards: () -> Unit) {
    val check = rememberCheckUp(id, ports, startAtOnce = false)
    val keptOff by remember(id) { ports.checkUp.keptOff(id) }.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val ui = check.ui
    Column {
        ActionRow(RowTexts(stringResource(R.string.computers_check_cards), icon = FamiliarIcon.Key), openCards)
        if (keptOff) {
            FamiliarButton(
                stringResource(R.string.computers_set_up_background),
                { scope.launch { ports.checkUp.setUpBackground(id) } },
            )
        }
        if (ui == null) {
            FamiliarButton(stringResource(R.string.computers_check_run), check.again)
        } else {
            if (ui.isFinished) FamiliarButton(stringResource(R.string.computers_check_again), check.again)
            CheckUpList(ui.rows, check.chosenPath, CheckActions(check.usePath, openCards))
        }
    }
}
