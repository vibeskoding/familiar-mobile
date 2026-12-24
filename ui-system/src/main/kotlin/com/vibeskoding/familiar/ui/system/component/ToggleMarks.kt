package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SwitchTokens
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The switch at the end of a row; the row itself is the control. The track off reaches 3:1 on every surface. */
@Composable
internal fun SwitchMark(checked: Boolean) {
    val palette = FamiliarTheme.palette
    val track = if (checked) palette.accent.accent else palette.surface.foregroundMuted
    Box(
        modifier = Modifier
            .size(SwitchTokens.trackWidth.toComposeDp(), SwitchTokens.trackHeight.toComposeDp())
            .background(track.toColor(), boxShape)
            .padding(SwitchTokens.inset.toComposeDp()),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        val thumb = RoundedCornerShape(ShapeTokens.switchThumb.toComposeDp())
        Box(Modifier.size(SwitchTokens.thumb.toComposeDp()).background(palette.surface.background.toColor(), thumb))
    }
}

/** The tick box at the end of a row; the row itself is the control. */
@Composable
internal fun CheckMark(checked: Boolean) {
    val palette = FamiliarTheme.palette
    val box = Modifier.size(SwitchTokens.check.toComposeDp())
    if (checked) {
        FamiliarIconImage(
            icon = FamiliarIcon.Check,
            label = null,
            modifier = box.background(palette.accent.accent.toColor()),
            colour = palette.accent.onAccent,
            size = SwitchTokens.check,
        )
    } else {
        Box(box.border(SwitchTokens.inset.toComposeDp() / 2, palette.surface.foregroundMuted.toColor()))
    }
}
