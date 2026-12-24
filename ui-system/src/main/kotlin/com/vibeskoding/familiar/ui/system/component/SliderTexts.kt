package com.vibeskoding.familiar.ui.system.component

import androidx.compose.runtime.Immutable

/** What a reader of the screen hears of a slider: what it sets, and the value it stands at. */
@Immutable
data class SliderTexts(val name: String, val value: String)
