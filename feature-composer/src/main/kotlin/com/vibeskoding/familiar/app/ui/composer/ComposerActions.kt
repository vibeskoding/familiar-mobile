package com.vibeskoding.familiar.app.ui.composer

/** What the box can do. [onMention] gets the place of a typed `@`, or null when the menu asked. */
internal data class ComposerActions(
    val onSend: () -> Unit,
    val onQueue: () -> Unit,
    val onStop: () -> Unit,
    val onMention: (typedAt: Int?) -> Unit,

    /** Opens the picker of model and effort. */
    val onModel: () -> Unit,

    /** Makes the box a command line; null where no command can be run. */
    val onShell: (() -> Unit)?,
)
