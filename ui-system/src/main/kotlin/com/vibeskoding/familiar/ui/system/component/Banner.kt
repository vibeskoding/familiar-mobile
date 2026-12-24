package com.vibeskoding.familiar.ui.system.component

import androidx.compose.runtime.Immutable

/** What a banner is about; it picks the icon and the colour, and an error is announced at once. */
enum class BannerTone { Info, Success, Warning, Error }

/** The one button of a banner or a message. */
@Immutable
data class NoticeAction(val label: String, val onClick: () -> Unit)

/** Something that stays true for a while, such as a lost connection. */
@Immutable
data class Banner(val tone: BannerTone, val text: String, val action: NoticeAction? = null)
