package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * What went wrong, on one line after a "!" that says so without the colour. A tap opens a [text] that does not fit on
 * the line; a text that fits is no control. A screen reader always gets the whole text.
 */
@Composable
fun ErrorLine(text: String, modifier: Modifier = Modifier) {
    val danger = FamiliarTheme.palette.accent.danger
    var isOpen by rememberSaveable(text) { mutableStateOf(false) }
    var isCut by rememberSaveable(text) { mutableStateOf(false) }
    val label = stringResource(R.string.system_show_all)
    val opens = if (isCut && !isOpen) Modifier.clickable(onClickLabel = label) { isOpen = true } else Modifier
    Row(modifier.then(opens), Arrangement.spacedBy(SpacingTokens.inline.toComposeDp())) {
        FamiliarIconImage(FamiliarIcon.Error, stringResource(R.string.system_error), colour = danger)
        BasicText(
            text = text,
            modifier = Modifier.weight(1f, fill = false),
            style = TextRole.Meta.style.copy(color = danger.toColor()),
            maxLines = if (isOpen) Int.MAX_VALUE else 1,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!isOpen) isCut = it.hasVisualOverflow },
        )
    }
}
