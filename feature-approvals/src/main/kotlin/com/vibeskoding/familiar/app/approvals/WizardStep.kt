package com.vibeskoding.familiar.app.approvals

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.approvals.CardsSetupModel
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The cards page of one computer with the way on below it, so that the step can always be left. */
@Composable
internal fun WizardStep(
    model: CardsSetupModel,
    computerId: Long,
    navigator: Navigator,
    modifier: Modifier,
    onDone: () -> Unit,
) {
    Column(modifier) {
        SetupPane(model, computerId, navigator, Modifier.weight(1f))
        val inset = Modifier.fillMaxWidth().padding(SpacingTokens.padding.toComposeDp())
        FamiliarButton(stringResource(R.string.approvals_setup_continue), onDone, inset)
    }
}
