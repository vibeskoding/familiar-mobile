package com.vibeskoding.familiar.ui.system.component

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon

/** What a row says: its [title], a second line of [help] or state, and an [icon] in front. */
@Immutable
data class RowTexts(val title: String, val help: String? = null, val icon: FamiliarIcon? = null)
