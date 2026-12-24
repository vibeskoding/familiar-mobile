package com.vibeskoding.familiar.ui.system.component

/** The texts of a field: its [label], a [hint] shown while it is empty, and the [problem] with what was typed. */
data class FieldTexts(val label: String, val hint: String = "", val problem: String? = null)
