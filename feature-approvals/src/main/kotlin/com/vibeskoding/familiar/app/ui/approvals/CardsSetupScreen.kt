package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardsPageUi
import com.vibeskoding.familiar.app.presentation.approvals.CardsUi
import com.vibeskoding.familiar.app.presentation.approvals.PhoneUi
import com.vibeskoding.familiar.app.presentation.approvals.SetupStep
import com.vibeskoding.familiar.core.approval.cardLine
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.Banner
import com.vibeskoding.familiar.ui.system.component.BannerTone
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.CodeBlock
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The approval cards of one computer (US-013 to US-015): their state, and the consent before anything is installed.
 * No other app may cover it: a person has to see what they agree to.
 */
@Composable
internal fun CardsSetupScreen(ui: CardsPageUi, actions: SetupActions, modifier: Modifier = Modifier) {
    SecureSurface {
        when (val step = ui.step) {
            is SetupStep.Overview -> Overview(ui.cards, step, actions, modifier)

            SetupStep.AskingNewKey -> {
                Overview(ui.cards, SetupStep.Overview(), actions, modifier)
                NewKeyQuestion(actions.installed.newKey)
            }

            is SetupStep.Asking -> ConsentPage(step.consent, actions.consent, modifier)

            is SetupStep.AskingRemoval -> RemovalPage(step.backup, actions.installed.removal, modifier)

            SetupStep.Reading -> Working(R.string.approvals_setup_reading, actions, modifier)

            SetupStep.Installing -> Working(R.string.approvals_setup_installing, actions, modifier)

            SetupStep.Removing -> Working(R.string.approvals_setup_removing, actions, modifier)
        }
    }
}

@Composable
private fun NewKeyQuestion(actions: NewKeyActions) {
    val name = stringResource(R.string.approvals_setup_new_key)
    ConfirmDialog(
        texts = ConfirmTexts(name, stringResource(R.string.approvals_setup_new_key_body), name),
        onConfirm = actions.onRenew,
        onCancel = actions.onClose,
    )
}

@Composable
private fun Working(text: Int, actions: SetupActions, modifier: Modifier) {
    val frame = PageFrame(stringResource(R.string.approvals_setup_title), actions.onBack)
    SetupPage(frame, actions = {}, modifier) { Status(stringResource(text)) }
}

/** One line that says how things are, also to a screen reader when it changes. */
@Composable
private fun Status(text: String) {
    FamiliarText(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, TextRole.Row)
}

@Composable
private fun Overview(cards: CardsUi, step: SetupStep.Overview, actions: SetupActions, modifier: Modifier) {
    val problem = step.problem?.let { Banner(BannerTone.Error, stringResource(noticeOf(it))) }
    val isNew = step.justInstalled && cards == CardsUi.On
    val installed = Banner(BannerTone.Success, stringResource(R.string.approvals_setup_installed)).takeIf { isNew }
    val frame = PageFrame(
        title = stringResource(R.string.approvals_setup_title),
        onBack = actions.onBack,
        banners = listOfNotNull(problem, installed),
    )
    SetupPage(frame, { OverviewActions(cards, actions) }, modifier) {
        Status(stringResource(stateOf(cards)))
        step.problem?.let { FamiliarText(detailOf(it)) }
        if (isNew) FamiliarText(stringResource(R.string.approvals_setup_restart_sessions))
        FamiliarText(stringResource(explanationOf(cards)))
        if (cards is CardsUi.NewPhones) Phones(cards.phones)
    }
}

@Composable
private fun Phones(phones: List<PhoneUi>) = phones.forEach { phone ->
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(SpacingTokens.s1.toComposeDp())) {
        FamiliarText(nameOf(phone), role = TextRole.Row)
        CodeBlock(cardLine(phone.fingerprint))
    }
}

/** The name is what the other phone calls itself; only the fingerprint proves which one it is. */
@Composable
internal fun nameOf(phone: PhoneUi): String =
    if (phone.known) cardLine(phone.name) else stringResource(R.string.approvals_setup_unknown_phone)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverviewActions(cards: CardsUi, actions: SetupActions) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp(), Alignment.End),
    ) {
        if (isInstalled(cards)) {
            Quiet(R.string.approvals_setup_remove, actions.installed.removal.onAsk)
            // For a key that stopped working, after a change of the fingerprints for example.
            if (cards !is CardsUi.CliTooOld) Quiet(R.string.approvals_setup_new_key, actions.installed.newKey.onAsk)
        }
        when (cards) {
            CardsUi.NotChecked -> Main(R.string.approvals_history_retry, actions.onLook)
            is CardsUi.Off -> Main(R.string.approvals_setup_start, actions.onPrepare)
            CardsUi.Outdated -> Main(R.string.approvals_setup_update, actions.onPrepare)
            CardsUi.Changed -> Main(R.string.approvals_setup_reinstall, actions.onPrepare)
            is CardsUi.NewPhones -> NewPhoneActions(cards.phones, actions)
            CardsUi.On, CardsUi.AppTooOld, is CardsUi.CliTooOld -> Unit
        }
    }
}

/** A line that no Familiar wrote cannot be confirmed; a reinstall leaves it out. */
@Composable
private fun NewPhoneActions(phones: List<PhoneUi>, actions: SetupActions) {
    Quiet(R.string.approvals_setup_not_mine, actions.onPrepare)
    if (phones.all(PhoneUi::known)) {
        Main(R.string.approvals_setup_mine) { actions.onConfirm(phones) }
    }
}

@Composable
private fun Main(label: Int, onClick: () -> Unit) =
    FamiliarButton(stringResource(label), onClick, weight = ButtonWeight.Primary)

@Composable
private fun Quiet(label: Int, onClick: () -> Unit) = FamiliarButton(stringResource(label), onClick)
