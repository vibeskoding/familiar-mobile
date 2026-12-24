package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.app.presentation.approvals.ConsentUi
import com.vibeskoding.familiar.app.presentation.approvals.PhoneUi

/** What the page of the approval cards can ask for; [consent] and [removal] belong to its two questions. */
@Immutable
internal class SetupActions(
    val onBack: () -> Unit,
    val onLook: () -> Unit,
    val onPrepare: () -> Unit,
    val onConfirm: (List<PhoneUi>) -> Unit,
    val consent: ConsentActions,
    val installed: InstalledActions,
)

/** What can be done with cards that are installed already. */
@Immutable
internal class InstalledActions(val removal: RemovalActions, val newKey: NewKeyActions)

/** The new approval key: asking for it, and the yes or no to the question. */
@Immutable
internal class NewKeyActions(val onAsk: () -> Unit, val onRenew: () -> Unit, val onClose: () -> Unit)

/** The answers to the consent. [onClose] is none: nothing is installed and nothing is remembered. */
@Immutable
internal class ConsentActions(
    val onInstall: (ConsentUi, Set<String>) -> Unit,
    val onDecline: () -> Unit,
    val onClose: () -> Unit,
)

/** The removal and its question. [timeOf] gives the local date and time with its offset. */
@Immutable
internal class RemovalActions(
    val onAsk: () -> Unit,
    val onRemove: () -> Unit,
    val onRestore: () -> Unit,
    val onClose: () -> Unit,
    val timeOf: (Long) -> String,
)
