package com.vibeskoding.familiar.app.terminal

import androidx.compose.runtime.Immutable

/** Where the view goes after the question for trust: [onAccepted], or [onBack] when nothing started. */
@Immutable
internal class TrustWays(val onAccepted: () -> Unit, val onBack: () -> Unit)
