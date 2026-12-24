package com.vibeskoding.familiar.app.ui.update

import androidx.compose.runtime.Immutable

/** What a person can do about updates. */
@Immutable
class UpdateActions(
    val check: () -> Unit,
    val download: () -> Unit,
    val install: () -> Unit,
    /** Opens Android's page where the person allows installs. */
    val openPermissionPage: () -> Unit,
    /** The person may have come back from that page. */
    val recheckPermission: () -> Unit,
)
