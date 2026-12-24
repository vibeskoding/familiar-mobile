package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** What went wrong, after a red mark with a name, so that the error is never told by its colour alone. */
@Composable
internal fun ErrorLine(text: String, modifier: Modifier = Modifier) {
    val danger = FamiliarTheme.palette.accent.danger
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarIconImage(FamiliarIcon.Error, stringResource(R.string.approvals_error_mark), colour = danger)
        FamiliarText(text, role = TextRole.Meta, colour = danger)
    }
}
