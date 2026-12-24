package com.vibeskoding.familiar.ui.system.component

import androidx.compose.runtime.Immutable

/** The texts of a question: [confirm] names the action ("Delete file"), never just "OK". */
@Immutable
data class ConfirmTexts(val title: String, val body: String, val confirm: String)
