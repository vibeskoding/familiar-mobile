package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.core.design.OverlayTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.R
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The one place for banners in a pane (DEC-103). It shows the most serious of [banners] on one line, and "+N" for the
 * others; a tap shows all of them in full. It takes no room while there are none.
 */
@Composable
fun BannerSlot(banners: List<Banner>, modifier: Modifier = Modifier) {
    if (banners.isEmpty()) return
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val ordered = banners.sortedByDescending { it.tone }
    Column(modifier.fillMaxWidth()) {
        if (isOpen) {
            ordered.forEach { BannerRow(it, maxLines = Int.MAX_VALUE, onTap = { isOpen = false }) }
        } else {
            BannerRow(ordered.first(), maxLines = 1, onTap = { isOpen = true }, hidden = ordered.size - 1)
        }
    }
}

@Composable
private fun BannerRow(banner: Banner, maxLines: Int, onTap: () -> Unit, hidden: Int = 0) {
    val palette = FamiliarTheme.palette
    val (icon, colour) = when (banner.tone) {
        BannerTone.Info -> FamiliarIcon.Info to palette.accent.accent
        BannerTone.Success -> FamiliarIcon.Check to palette.accent.success
        BannerTone.Warning -> FamiliarIcon.Warning to palette.accent.warning
        BannerTone.Error -> FamiliarIcon.Error to palette.accent.danger
    }
    val urgency = if (banner.tone == BannerTone.Error) LiveRegionMode.Assertive else LiveRegionMode.Polite
    val label = stringResource(if (maxLines == 1) R.string.system_show_all else R.string.system_show_less)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = OverlayTokens.banner.toComposeDp())
            // An opened notice has several lines, which must not touch the edges.
            .padding(SpacingTokens.edge.toComposeDp(), SpacingTokens.tight.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.inline.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarIconImage(icon, label = null, colour = colour)
        FamiliarText(
            text = banner.text,
            modifier = Modifier
                .weight(1f)
                .clickable(onClickLabel = label, onClick = onTap)
                .semantics { liveRegion = urgency },
            role = TextRole.Meta,
            maxLines = maxLines,
        )
        if (hidden > 0) {
            val more = pluralStringResource(R.plurals.system_more_notices, hidden, hidden)
            Chip("+$hidden", onTap, Modifier.semantics { contentDescription = more })
        }
        banner.action?.let { Chip(it.label, it.onClick, selected = true) }
    }
}
