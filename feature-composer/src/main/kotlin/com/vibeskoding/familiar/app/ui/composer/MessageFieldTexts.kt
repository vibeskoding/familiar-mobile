package com.vibeskoding.familiar.app.ui.composer

import com.vibeskoding.familiar.app.presentation.composer.BoxKind

/** The names a text box needs, and what its text is: a command is set in the code font and never autocorrected. */
internal data class MessageFieldTexts(val label: String, val placeholder: String, val kind: BoxKind = BoxKind.Message)
