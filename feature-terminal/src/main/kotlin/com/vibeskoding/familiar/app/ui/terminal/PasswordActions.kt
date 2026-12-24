package com.vibeskoding.familiar.app.ui.terminal

import androidx.compose.runtime.Immutable

/** What becomes of the password field: the password goes to the program, or the person types without the field. */
@Immutable
class PasswordActions(val onSubmit: (CharSequence) -> Unit, val onClose: () -> Unit)
