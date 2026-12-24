package com.vibeskoding.familiar.app.ui.computers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.core.computer.SetupPlace
import com.vibeskoding.familiar.core.computer.SetupStep
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ErrorLine
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import com.vibeskoding.familiar.ui.system.R as SystemR

/**
 * One step of the wizard under the dots that say how far it is and the line of the guide (US-010.2, US-010.4). The
 * step brings its own bar; [onBack] is for the gesture, and null in a step that has no way back.
 */
@Composable
internal fun SetupFrame(
    step: SetupStep,
    place: SetupPlace,
    onBack: (() -> Unit)?,
    content: @Composable (Modifier) -> Unit,
) {
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    val surface = FamiliarTheme.palette.surface.background.toColor()
    Box(Modifier.fillMaxSize().background(surface).safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            StepDots(place, Modifier.align(Alignment.CenterHorizontally))
            GuideLine(step, place.position, Modifier.align(Alignment.CenterHorizontally))
            content(Modifier.weight(1f))
        }
        if (step is SetupStep.Done) Celebration(Modifier.matchParentSize())
    }
}

/** The page of the approval cards inside the wizard, with the way on under it (US-010.1, US-013). */
@Composable
internal fun SetupApprovals(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    page: @Composable (Modifier) -> Unit,
) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        page(Modifier.weight(1f).fillMaxWidth())
        val inset = SpacingTokens.edgeWide.toComposeDp()
        val width = Modifier.widthIn(max = CapTokens.dialog.toComposeDp())
        Box(width.padding(start = inset, end = inset, bottom = inset)) {
            PanelActions {
                FamiliarButton(
                    stringResource(R.string.computers_check_continue),
                    onContinue,
                    weight = ButtonWeight.Primary,
                )
            }
        }
    }
}

/** What is needed; the rest sits behind "Why?" (US-010.3). */
@Composable
internal fun SetupHello(onStart: () -> Unit, modifier: Modifier = Modifier) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    Panel(
        title = stringResource(R.string.computers_setup_title),
        modifier = modifier,
        actions = {
            FamiliarButton(stringResource(SystemR.string.add_computer), onStart, weight = ButtonWeight.Primary)
        },
    ) {
        FamiliarText(stringResource(R.string.computers_setup_needs))
        FamiliarButton(stringResource(R.string.computers_setup_why), { isOpen = !isOpen })
        if (isOpen) {
            CheckedLine(stringResource(R.string.computers_setup_why_ssh))
            CheckedLine(stringResource(R.string.computers_setup_why_command))
            CheckedLine(stringResource(R.string.computers_setup_why_time))
        }
    }
}

/** What is ready, and what the app does from now on without being asked (US-073.5). */
@Composable
internal fun SetupDone(computer: String, notStored: Boolean, onFinish: () -> Unit, modifier: Modifier = Modifier) {
    Panel(
        title = stringResource(R.string.computers_setup_ready),
        modifier = modifier,
        actions = {
            FamiliarButton(stringResource(R.string.computers_setup_finish), onFinish, weight = ButtonWeight.Primary)
        },
    ) {
        if (notStored) {
            ErrorLine(stringResource(SystemR.string.problem_storage))
        }
        CheckedLine(stringResource(R.string.computers_setup_ready_connected, computer))
        CheckedLine(stringResource(R.string.computers_setup_ready_trusted))
        CheckedLine(stringResource(R.string.computers_setup_ready_key))
        FamiliarText(
            text = stringResource(R.string.computers_setup_updates),
            role = TextRole.Meta,
            colour = FamiliarTheme.palette.surface.foregroundMuted,
        )
    }
}

@Composable
private fun CheckedLine(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.inline.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarIconImage(FamiliarIcon.Check, label = null, colour = FamiliarTheme.palette.accent.success)
        FamiliarText(text)
    }
}
