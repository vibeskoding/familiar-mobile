package com.vibeskoding.familiar.app.ui.computers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.Banner
import com.vibeskoding.familiar.ui.system.component.BannerSlot
import com.vibeskoding.familiar.ui.system.component.BannerTone
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.NoticeAction
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Why the app wants to notify, before Android asks (US-056.1). Closing it is "Not now". */
@Composable
internal fun NotifyExplanation(onContinue: () -> Unit, onLater: () -> Unit) {
    ContentSheet(stringResource(R.string.computers_notify_title), onDismiss = onLater) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(SpacingTokens.padding.toComposeDp()),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.section.toComposeDp()),
        ) {
            FamiliarText(stringResource(R.string.computers_notify_explained))
            val gap = SpacingTokens.dialogButtonGap.toComposeDp()
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(gap, Alignment.End)) {
                FamiliarButton(stringResource(R.string.computers_notify_later), onLater)
                val allow = stringResource(R.string.computers_notify_allow)
                FamiliarButton(allow, onContinue, weight = ButtonWeight.Primary)
            }
        }
    }
}

/** The person is told what they miss, with the way to the settings of Android (US-056). One line at 360 dp and less. */
@Composable
internal fun NotifyOffLine(onTurnOn: () -> Unit, onHide: () -> Unit) {
    val turnOn = NoticeAction(stringResource(R.string.computers_notify_settings), onTurnOn)
    HideableLine(Banner(BannerTone.Warning, stringResource(R.string.computers_notify_off), turnOn), onHide)
}

/** A quiet line of the session list that the person can hide. */
@Composable
internal fun HideableLine(banner: Banner, onHide: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BannerSlot(listOf(banner), Modifier.weight(1f))
        IconAction(UiAction.Close, stringResource(R.string.computers_put_away), onHide)
    }
}
