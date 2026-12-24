package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.presentation.composer.ComposerState
import com.vibeskoding.familiar.app.presentation.composer.PromptAction
import com.vibeskoding.familiar.app.presentation.composer.promptActions
import com.vibeskoding.familiar.core.compose.OutgoingPrompt
import com.vibeskoding.familiar.core.compose.PromptDelivery
import com.vibeskoding.familiar.core.compose.PromptKind
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The messages that are not in the transcript yet, oldest first (US-184, US-194). */
@Composable
internal fun OutgoingMessages(
    view: ComposerState,
    onAction: (PromptAction, OutgoingPrompt) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(SpacingTokens.s3.toComposeDp())) {
        val items = view.outbox.items
        items.forEachIndexed { index, prompt ->
            key(prompt.id) { OutgoingMessage(prompt, view, Place(index + 1, items.size), onAction) }
        }
    }
}

private data class Place(val number: Int, val of: Int)

@Composable
private fun OutgoingMessage(
    prompt: OutgoingPrompt,
    view: ComposerState,
    place: Place,
    onAction: (PromptAction, OutgoingPrompt) -> Unit,
) {
    val share = view.typing?.takeIf { it.id == prompt.id && prompt.typedText.length > PROGRESS_FROM_CHARS }?.share
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Bubble(prompt, place)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s2.toComposeDp(), Alignment.End),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            FamiliarText(
                text = statusOf(prompt, view.outbox, share),
                role = TextRole.Meta,
                colour = FamiliarTheme.palette.surface.foregroundMuted,
            )
            promptActions(prompt, writing = share != null).forEach { action ->
                ActionButton(action, prompt, view.canType) { onAction(action, prompt) }
            }
        }
    }
}

private val ComposerState.canType: Boolean get() = outbox.typingBlock == null

@Composable
private fun ActionButton(action: PromptAction, prompt: OutgoingPrompt, canType: Boolean, onClick: () -> Unit) {
    val label = stringResource(labelOf(action))
    val name = stringResource(R.string.composer_action_name, label, prompt.text.preview())
    FamiliarButton(
        label = label,
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = name },
        // Everything else writes nothing into the session, so it works at any time.
        enabled = action != PromptAction.SendNow || canType,
    )
}

@Composable
private fun Bubble(prompt: OutgoingPrompt, place: Place) {
    val palette = FamiliarTheme.palette
    val edge = if (prompt.delivery == PromptDelivery.NotSent) palette.accent.danger else palette.surface.foregroundMuted
    val name = stringResource(R.string.composer_outgoing_name, place.number, place.of)
    Row(Modifier.fillMaxWidth(), Arrangement.End) {
        Spacer(Modifier.weight(1f - BUBBLE_SHARE))
        Column(
            modifier = Modifier
                .weight(BUBBLE_SHARE, fill = false)
                .outline(edge.toColor(), dashed = prompt.delivery == PromptDelivery.Held)
                .padding(SpacingTokens.edge.toComposeDp(), SpacingTokens.rowPad.toComposeDp()),
        ) {
            FoldedText(prompt.id, name, shownText(prompt))
        }
    }
}

/** The first six lines of [text], and the rest on demand. A screen reader hears [name] and the whole text. */
@Composable
private fun FoldedText(id: String, name: String, text: String) {
    var open by rememberSaveable(id) { mutableStateOf(false) }
    var folded by remember(id) { mutableStateOf(false) }
    val colour = FamiliarTheme.palette.surface.foreground.toColor()
    BasicText(
        text = if (open) text else text.take(FOLDED_CHARS),
        modifier = Modifier.semantics { contentDescription = "$name $text" },
        style = TextRole.Body.style.copy(color = colour),
        overflow = TextOverflow.Ellipsis,
        maxLines = if (open) Int.MAX_VALUE else FOLDED_LINES,
        onTextLayout = { if (!open) folded = it.hasVisualOverflow || text.length > FOLDED_CHARS },
    )
    if (folded) {
        val label = stringResource(if (open) R.string.composer_show_less else R.string.composer_show_more)
        FamiliarButton(label, onClick = { open = !open })
    }
}

@Composable
private fun shownText(prompt: OutgoingPrompt): String = when (prompt.kind) {
    PromptKind.Message -> prompt.typedText
    PromptKind.Shell -> stringResource(R.string.composer_shell_text, prompt.text)
    PromptKind.Compaction -> stringResource(R.string.composer_compaction)
}

private fun Modifier.outline(colour: Color, dashed: Boolean): Modifier = drawBehind {
    val dash = ShapeTokens.dash.toComposeDp().toPx()
    val radius = ShapeTokens.box.toComposeDp().toPx()
    val effect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(dash, dash)) else null
    drawRoundRect(colour, cornerRadius = CornerRadius(radius), style = Stroke(dash / DASH_TO_LINE, pathEffect = effect))
}

private fun String.preview(): String = take(PREVIEW_CHARS).replace('\n', ' ')

/** A share is shown for messages that take long enough to read it (US-027.4). */
private const val PROGRESS_FROM_CHARS = 256 * 1024
private const val PREVIEW_CHARS = 60
private const val FOLDED_LINES = 6

/** Six lines never show more than this, so a folded message of any size costs the same to lay out. */
private const val FOLDED_CHARS = 4_000
private const val BUBBLE_SHARE = 0.85f
private const val DASH_TO_LINE = 4
