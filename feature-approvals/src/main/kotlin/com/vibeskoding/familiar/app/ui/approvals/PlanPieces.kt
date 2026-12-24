package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.core.approval.PlanSpan
import com.vibeskoding.familiar.core.approval.PlanSpanKind
import com.vibeskoding.familiar.core.approval.planSpans
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.Palette
import com.vibeskoding.familiar.ui.system.component.FamiliarMenu
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.IconAction
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * A run of lines of a plan in [role], with its own characters: bold words and code keep their marks. A web address can
 * be copied without being opened (DEC-221); a tap on it only offers that and names where it leads.
 */
@Composable
internal fun PlanLines(text: String, role: TextRole, modifier: Modifier = Modifier) {
    val palette = FamiliarTheme.palette
    var asked by remember(text) { mutableStateOf<String?>(null) }
    val shown = remember(text, palette) { annotated(text, palette) { asked = it } }
    val copy = rememberCopy()
    Box {
        BasicText(shown, modifier.fillMaxWidth(), role.style.copy(color = palette.surface.foreground.toColor()))
        asked?.let { address ->
            val label = stringResource(R.string.approvals_link_copy, address)
            FamiliarMenu(listOf(MenuEntry(UiAction.Copy, label, { copy(address) })), onDismiss = { asked = null })
        }
    }
}

private fun annotated(text: String, palette: Palette, onLink: (String) -> Unit): AnnotatedString {
    val linkStyles = TextLinkStyles(
        style = SpanStyle(palette.accent.accent.toColor(), textDecoration = TextDecoration.Underline),
        focusedStyle = SpanStyle(background = palette.surface.surfaceVariant.toColor()),
    )
    return buildAnnotatedString {
        append(text)
        planSpans(text).forEach { span ->
            if (span.kind == PlanSpanKind.Link) {
                val address = text.substring(span.start, span.end)
                addLink(LinkAnnotation.Clickable(address, linkStyles) { onLink(address) }, span.start, span.end)
            } else {
                addStyle(styleOf(span, palette), span.start, span.end)
            }
        }
    }
}

private fun styleOf(span: PlanSpan, palette: Palette): SpanStyle = when (span.kind) {
    PlanSpanKind.Bold -> SpanStyle(fontWeight = FontWeight.SemiBold)

    PlanSpanKind.Code ->
        SpanStyle(fontFamily = FontFamily.Monospace, background = palette.surface.surfaceVariant.toColor())

    PlanSpanKind.Link -> SpanStyle()
}

/** A block of code of a plan: it wraps, and its Copy gives the source characters (DEC-227). */
@Composable
internal fun PlanCode(text: String, source: String?) {
    val copy = rememberCopy()
    val background = FamiliarTheme.palette.code.background.toColor()
    Box(Modifier.fillMaxWidth().background(background)) {
        // Room for the button, so that no character lies below it.
        val end = if (source == null) Modifier else Modifier.padding(end = ControlTokens.hitTouch.toComposeDp())
        FamiliarText(text, Modifier.fillMaxWidth().then(end), TextRole.Code)
        source?.let {
            val label = stringResource(R.string.approvals_plan_copy_block)
            IconAction(UiAction.Copy, label, { copy(it) }, Modifier.align(Alignment.TopEnd))
        }
    }
}
