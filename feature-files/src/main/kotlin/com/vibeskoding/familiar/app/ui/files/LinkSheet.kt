package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The real target of a link in a document. The app opens no address from a file; the person can copy it. */
@Composable
internal fun LinkSheet(address: String, onCopy: (String) -> Unit, onDismiss: () -> Unit) {
    ContentSheet(stringResource(R.string.files_link_title), onDismiss) {
        SheetText(visibleText(address))
        FamiliarButton(
            label = stringResource(R.string.files_link_copy),
            onClick = {
                onCopy(address)
                onDismiss()
            },
            modifier = Modifier.padding(SpacingTokens.padding.toComposeDp()),
        )
    }
}
