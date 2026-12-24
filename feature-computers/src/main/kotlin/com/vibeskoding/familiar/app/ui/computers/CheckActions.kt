package com.vibeskoding.familiar.app.ui.computers

/** What a person can do about a row. [usePath] is given the path that was typed; [setUpCards] is null without one. */
internal class CheckActions(val usePath: (String) -> Unit, val setUpCards: (() -> Unit)? = null)

/** What the check-up step of the wizard can do. */
internal class CheckStepActions(val usePath: (String) -> Unit, val again: () -> Unit, val goOn: () -> Unit)
