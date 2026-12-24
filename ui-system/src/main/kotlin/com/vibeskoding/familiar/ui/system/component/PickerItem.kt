package com.vibeskoding.familiar.ui.system.component

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon

/** One row of a picker. [key] is what the caller gets back; two rows never share one. */
@Immutable
data class PickerItem(val key: String, val label: String, val detail: String? = null, val icon: FamiliarIcon? = null)
