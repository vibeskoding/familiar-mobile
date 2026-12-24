package com.vibeskoding.familiar.app.ui.composer

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.presentation.composer.ModePresenter
import com.vibeskoding.familiar.app.presentation.composer.ModeState
import com.vibeskoding.familiar.app.presentation.composer.ModeStep
import com.vibeskoding.familiar.app.presentation.composer.ModeTrouble
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.ActionIcons
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The mode of the session in the footer and the way to switch it. Absent where the switch is not proven. */
@Composable
internal fun ModeControl(presenter: ModePresenter, known: SessionMode?) {
    val isOffered by presenter.isOffered.collectAsStateWithLifecycle(false)
    if (!isOffered) return
    FooterButton(
        icon = known?.let(::iconOf) ?: FamiliarIcon.Help,
        label = known?.let { stringResource(R.string.composer_mode_name, stringResource(wordOf(it))) }
            ?: stringResource(R.string.composer_mode_unknown),
        onClick = presenter::open,
        tone = if (known == SessionMode.Bypass) FooterTone.Danger else FooterTone.Quiet,
    )
}

/** The picker, its questions and its result; nothing while it is closed. */
@Composable
internal fun ModeSheet(presenter: ModePresenter, state: ModeState) {
    when (val step = state.step) {
        ModeStep.Closed -> Unit

        is ModeStep.Confirming -> ConfirmDialog(textsOf(step), presenter::confirm, presenter::dismiss)

        is ModeStep.Choosing -> ContentSheet(stringResource(R.string.composer_mode_title), presenter::dismiss) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                SessionMode.entries.forEach { mode -> ModeRow(mode, mode == step.current) { presenter.pick(mode) } }
            }
        }

        ModeStep.Reading -> Message(stringResource(R.string.composer_mode_reading), presenter::dismiss)

        is ModeStep.Switching ->
            Message(stringResource(R.string.composer_mode_switching, stringResource(wordOf(step.target)))) {
                presenter.dismiss()
            }

        is ModeStep.Failed -> Message(stringResource(textOf(step.trouble)), presenter::dismiss)
    }
}

@Composable
private fun ModeRow(mode: SessionMode, isCurrent: Boolean, onPick: () -> Unit) {
    ActionRow(
        texts = RowTexts(stringResource(wordOf(mode)), stringResource(hintOf(mode)), iconOf(mode)),
        onClick = onPick,
        modifier = Modifier.semantics { selected = isCurrent },
        trailing = {
            if (isCurrent) {
                FamiliarIconImage(FamiliarIcon.Check, label = null, colour = FamiliarTheme.palette.accent.accent)
            }
        },
    )
}

@Composable
private fun Message(text: String, onDismiss: () -> Unit) {
    ContentSheet(stringResource(R.string.composer_mode_title), onDismiss) {
        FamiliarText(
            text,
            Modifier.padding(SpacingTokens.padding.toComposeDp())
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun textsOf(asked: ModeStep.Confirming): ConfirmTexts {
    val target = stringResource(wordOf(asked.target))
    val effect = stringResource(effectOf(asked.passed ?: asked.target))
    return ConfirmTexts(
        title = stringResource(R.string.composer_mode_question, target),
        body = asked.passed?.let {
            stringResource(R.string.composer_mode_passes, stringResource(wordOf(it))) + " " + effect
        } ?: effect,
        confirm = stringResource(R.string.composer_mode_switch),
    )
}

private fun iconOf(mode: SessionMode): FamiliarIcon = ActionIcons.of(
    when (mode) {
        SessionMode.AskFirst -> UiAction.AskBeforeEdits
        SessionMode.EditFreely -> UiAction.EditAutomatically
        SessionMode.PlanOnly -> UiAction.PlanMode
        SessionMode.Auto -> UiAction.AutoMode
        SessionMode.Bypass -> UiAction.BypassPermissions
    },
)

@StringRes
private fun wordOf(mode: SessionMode): Int = when (mode) {
    SessionMode.AskFirst -> R.string.composer_mode_ask_first
    SessionMode.EditFreely -> R.string.composer_mode_edit_freely
    SessionMode.PlanOnly -> R.string.composer_mode_plan_only
    SessionMode.Auto -> R.string.composer_mode_auto
    SessionMode.Bypass -> R.string.composer_mode_bypass
}

@StringRes
private fun hintOf(mode: SessionMode): Int = when (mode) {
    SessionMode.AskFirst -> R.string.composer_mode_ask_first_hint
    SessionMode.EditFreely -> R.string.composer_mode_edit_freely_hint
    SessionMode.PlanOnly -> R.string.composer_mode_plan_only_hint
    SessionMode.Auto -> R.string.composer_mode_auto_hint
    SessionMode.Bypass -> R.string.composer_mode_bypass_hint
}

/** What the person agrees to; only Bypass says more than its hint. */
@StringRes
private fun effectOf(mode: SessionMode): Int =
    if (mode == SessionMode.Bypass) R.string.composer_mode_bypass_effect else hintOf(mode)

@StringRes
private fun textOf(trouble: ModeTrouble): Int = when (trouble) {
    ModeTrouble.NotRunning -> R.string.composer_mode_not_running
    ModeTrouble.NotAtPrompt -> R.string.composer_mode_not_at_prompt
    ModeTrouble.TurnRuns -> R.string.composer_mode_turn_runs
    ModeTrouble.HeldElsewhere -> R.string.composer_mode_held
    ModeTrouble.NotOffered -> R.string.composer_mode_not_offered
    ModeTrouble.UnknownScreen -> R.string.composer_mode_unknown_screen
    ModeTrouble.Uncertain -> R.string.composer_mode_uncertain
    ModeTrouble.HostFailed -> R.string.composer_mode_host_failed
}
