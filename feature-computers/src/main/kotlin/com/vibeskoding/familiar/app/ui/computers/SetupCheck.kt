package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.app.presentation.computers.CheckUpUi
import com.vibeskoding.familiar.core.computer.CheckState
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton

/**
 * The check-up of the wizard (US-011.8). When it is done, the keyboard starts on the first failed row, else on
 * Continue. [ui] is null until the first row is there.
 */
@Composable
internal fun SetupCheck(ui: CheckUpUi?, chosenPath: String, actions: CheckStepActions, modifier: Modifier = Modifier) {
    val firstProblem = remember { FocusRequester() }
    val goOn = remember { FocusRequester() }
    val isFinished = ui?.isFinished == true
    LaunchedEffect(isFinished) {
        if (isFinished) {
            val failed = ui.rows.any { it.state is CheckState.Failed }
            (if (failed) firstProblem else goOn).requestFocus()
        }
    }
    Panel(
        title = stringResource(R.string.computers_check_title),
        modifier = modifier,
        actions = {
            if (isFinished) FamiliarButton(stringResource(R.string.computers_check_again), actions.again)
            FamiliarButton(
                stringResource(R.string.computers_check_continue),
                actions.goOn,
                Modifier.focusRequester(goOn),
                weight = ButtonWeight.Primary,
            )
        },
    ) {
        ui?.let { CheckUpList(it.rows, chosenPath, CheckActions(actions.usePath), firstProblem = firstProblem) }
    }
}
