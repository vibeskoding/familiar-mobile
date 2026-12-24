package com.vibeskoding.familiar.ui.system.render

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.render.visibleText
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.launch

/** A block is laid out as one text, so a longer one starts with this many lines and shows the rest when asked. */
private const val FIRST_LINES = 200

/** Puts a text on the clipboard. The system itself says that something was copied. */
@Composable
internal fun rememberCopy(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(clipboard, scope) {
        { text ->
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, text))) }
        }
    }
}

/** A block of [code] that scrolls sideways, with its language and a way to copy it on its top corners. */
@Composable
internal fun CodeBlockView(code: CodeInput, modifier: Modifier = Modifier) {
    val colours = FamiliarTheme.palette.code
    val shape = RoundedCornerShape(ShapeTokens.box.toComposeDp())
    val copy = rememberCopy()
    val lines = remember(code.text) { code.text.count { it == '\n' } + 1 }
    var isWhole by rememberSaveable { mutableStateOf(false) }
    val isCut = lines > FIRST_LINES && !isWhole
    val shown = remember(code.text, isCut) {
        if (isCut) code.text.lineSequence().take(FIRST_LINES).joinToString("\n") else code.text
    }
    Column(
        modifier.fillMaxWidth().clip(shape).background(colours.background.toColor())
            .border(hairline(), colours.border.toColor(), shape),
    ) {
        Box(Modifier.fillMaxWidth()) {
            Column {
                code.language?.let {
                    FamiliarText(
                        text = visibleText(it).text,
                        modifier = Modifier.padding(
                            start = SpacingTokens.padding.toComposeDp(),
                            top = SpacingTokens.s1.toComposeDp(),
                            end = ControlTokens.hitTouch.toComposeDp(),
                        ),
                        role = TextRole.Meta,
                        colour = FamiliarTheme.palette.surface.foregroundMuted,
                        maxLines = 1,
                    )
                }
                Box(Modifier.horizontalScroll(rememberScrollState())) {
                    CodeText(
                        CodeInput(shown, code.language),
                        Modifier.padding(SpacingTokens.padding.toComposeDp(), SpacingTokens.rowPad.toComposeDp())
                            .padding(end = ControlTokens.hitTouch.toComposeDp()),
                    )
                }
            }
            val label = stringResource(R.string.render_copy_code)
            IconAction(FamiliarIcon.ContentCopy, label, { copy(code.text) }, Modifier.align(Alignment.TopEnd))
        }
        if (isCut) FamiliarButton(pluralStringResource(R.plurals.render_all_lines, lines, lines), { isWhole = true })
    }
}
