package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.DensityDp
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A text in one of the roles of the theme. */
@Composable
fun FamiliarText(
    text: String,
    modifier: Modifier = Modifier,
    role: TextRole = TextRole.Body,
    colour: Argb = FamiliarTheme.palette.surface.foreground,
    maxLines: Int = Int.MAX_VALUE,
    align: TextAlign = TextAlign.Start,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = role.style.copy(color = colour.toColor(), textAlign = align),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** A tinted icon. [label] is what a screen reader says; `null` when a text beside it says the same. */
@Composable
fun FamiliarIconImage(
    icon: FamiliarIcon,
    label: String?,
    modifier: Modifier = Modifier,
    colour: Argb = FamiliarTheme.palette.surface.foreground,
    size: DensityDp = IconTokens.row,
) {
    Image(
        painter = painterResource(icon.resId),
        contentDescription = label,
        modifier = modifier.size(size.toComposeDp()),
        colorFilter = ColorFilter.tint(colour.toColor()),
    )
}
