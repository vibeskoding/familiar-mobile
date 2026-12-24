package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardsUi
import com.vibeskoding.familiar.ui.system.component.Banner
import com.vibeskoding.familiar.ui.system.component.BannerSlot
import com.vibeskoding.familiar.ui.system.component.BannerTone
import com.vibeskoding.familiar.ui.system.component.NoticeAction

/** Says above the message box why no card can come, and leads to its page. A "no" is not asked again. */
@Composable
internal fun CardsNotice(cards: CardsUi, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val tone = toneOf(cards) ?: return
    val action = NoticeAction(stringResource(R.string.approvals_setup_open), onOpen)
    BannerSlot(listOf(Banner(tone, stringResource(noticeOf(cards)), action)), modifier.fillMaxWidth())
}

private fun toneOf(cards: CardsUi): BannerTone? = when (cards) {
    CardsUi.Changed, is CardsUi.NewPhones, is CardsUi.CliTooOld -> BannerTone.Warning
    CardsUi.AppTooOld, CardsUi.Outdated -> BannerTone.Info
    is CardsUi.Off -> BannerTone.Info.takeUnless { cards.declined }
    CardsUi.NotChecked, CardsUi.On -> null
}

private fun noticeOf(cards: CardsUi): Int = when (cards) {
    CardsUi.AppTooOld -> R.string.approvals_setup_notice_app
    is CardsUi.CliTooOld -> R.string.approvals_setup_notice_cli
    CardsUi.Changed -> R.string.approvals_setup_notice_changed
    is CardsUi.NewPhones -> R.string.approvals_setup_notice_phone
    is CardsUi.Off -> R.string.approvals_setup_notice
    CardsUi.Outdated -> R.string.approvals_setup_notice_outdated
    CardsUi.NotChecked, CardsUi.On -> stateOf(cards)
}
