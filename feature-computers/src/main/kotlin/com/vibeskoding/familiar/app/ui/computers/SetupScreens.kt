package com.vibeskoding.familiar.app.ui.computers

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.core.computer.SetupStep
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
 * One step of the wizard under the dots that say how far it is (US-010.2). The step brings its own bar; [onBack] is for
 * the gesture, and null in a step that has no way back.
 */
@Composable
internal fun SetupFrame(step: SetupStep, onBack: (() -> Unit)?, content: @Composable (Modifier) -> Unit) {
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    val surface = FamiliarTheme.palette.surface.background.toColor()
    Column(Modifier.fillMaxSize().background(surface).safeDrawingPadding()) {
        StepDots(step.position, Modifier.align(Alignment.CenterHorizontally))
        content(Modifier.weight(1f))
    }
}

/** The dots of the steps, filled up to [position]; a screen reader hears "Step 3 of 5" instead. */
@Composable
private fun StepDots(position: Int, modifier: Modifier) {
    val spoken = stringResource(R.string.computers_setup_step, position, SetupStep.COUNT)
    Row(
        modifier = modifier.padding(top = SpacingTokens.block.toComposeDp()).clearAndSetSemantics {
            contentDescription = spoken
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.inline.toComposeDp()),
    ) {
        val palette = FamiliarTheme.palette
        repeat(SetupStep.COUNT) { index ->
            val colour = if (index < position) palette.accent.accent else palette.surface.foregroundMuted
            Box(Modifier.size(SpacingTokens.s2.toComposeDp()).background(colour.toColor(), CircleShape))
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
