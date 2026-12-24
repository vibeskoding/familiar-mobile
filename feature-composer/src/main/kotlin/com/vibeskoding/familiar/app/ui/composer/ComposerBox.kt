package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.app.composer.R
import com.vibeskoding.familiar.app.presentation.composer.ComposerControl
import com.vibeskoding.familiar.app.presentation.composer.composerControls
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.QueueBlock
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.session.TurnState
import com.vibeskoding.familiar.ui.system.component.FamiliarMenu
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/**
 * The message box: the text on top, one line of [notices] when there is something to say, and the buttons below, the
 * [tools] of the session between the menu and Send.
 */
@Composable
internal fun ComposerBox(
    input: ComposerInput,
    outbox: OutboxState,
    notices: List<String>,
    actions: ComposerActions,
    modifier: Modifier = Modifier,
    tools: @Composable RowScope.() -> Unit,
) {
    val palette = FamiliarTheme.palette
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val field = input.text
    // The whole text is read only until its first visible character.
    val hasText by remember(field) { derivedStateOf { field.text.any { !it.isWhitespace() } } }
    val controls = composerControls(outbox, hasText)
    val onEnter = {
        when {
            !hasText -> Unit
            ComposerControl.Send in controls -> actions.onSend()
            else -> actions.onQueue()
        }
    }
    val shape = RoundedCornerShape(ShapeTokens.box.toComposeDp())
    val edge = edgeOf(input.mode, focused)
    val width = if (focused) SpacingTokens.s1.toComposeDp() / 2 else Dp.Hairline
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface.surface.toColor(), shape)
            .border(width, edge.toColor(), shape)
            .padding(horizontal = SpacingTokens.s3.toComposeDp())
            .padding(bottom = SpacingTokens.s1.toComposeDp()),
    ) {
        val texts = MessageFieldTexts(stringResource(R.string.composer_message), placeholder(outbox))
        MessageField(
            state = field,
            texts = texts,
            enterSends = input.enterSends,
            onSend = onEnter,
            interaction = interaction,
            modifier = Modifier.focusRequester(input.focus),
            watch = remember(actions) { MentionTrigger(actions.onMention) },
        )
        Notices(notices)
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = ControlTokens.composerFooter.toComposeDp()),
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AddMenu(actions)
            tools()
            SendButtons(controls, hasText, actions)
        }
    }
}

/** Danger in Bypass, accent in Auto, and else the mode says nothing (US-172). */
@Composable
private fun edgeOf(mode: SessionMode?, focused: Boolean): Argb {
    val palette = FamiliarTheme.palette
    return when {
        mode == SessionMode.Bypass -> palette.accent.danger
        mode == SessionMode.Auto || focused -> palette.accent.accent
        else -> palette.surface.border
    }
}

/** What can be put into the message. */
@Composable
private fun AddMenu(actions: ComposerActions) {
    var open by rememberSaveable { mutableStateOf(false) }
    val mention = stringResource(R.string.composer_mention)
    Box {
        FooterButton(FamiliarIcon.Add, stringResource(R.string.composer_add), onClick = { open = true })
        if (open) {
            FamiliarMenu(
                entries = listOf(MenuEntry(UiAction.Mention, mention, onClick = { actions.onMention(null) })),
                onDismiss = { open = false },
            )
        }
    }
}

@Composable
private fun placeholder(outbox: OutboxState): String = stringResource(
    when {
        outbox.typingBlock == QueueBlock.Offline -> R.string.composer_hint_offline
        outbox.typingBlock == QueueBlock.Asleep -> R.string.composer_hint
        outbox.typingBlock != null || outbox.turn == TurnState.Working -> R.string.composer_hint_queue
        else -> R.string.composer_hint
    },
)

/** Announced politely when it changes, so a screen reader hears it without losing its place. */
@Composable
private fun Notices(notices: List<String>) {
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        notices.forEach {
            FamiliarText(it, role = TextRole.Meta, colour = FamiliarTheme.palette.surface.foregroundMuted)
        }
    }
}

@Composable
private fun SendButtons(controls: Set<ComposerControl>, hasText: Boolean, actions: ComposerActions) {
    if (ComposerControl.Stop in controls) {
        val label = stringResource(R.string.composer_stop)
        FooterButton(FamiliarIcon.Stop, label, actions.onStop, tone = FooterTone.Danger)
    }
    if (ComposerControl.Queue in controls) {
        FooterButton(FamiliarIcon.History, stringResource(R.string.composer_queue), actions.onQueue)
    }
    if (ComposerControl.Send in controls) {
        FooterButton(
            icon = FamiliarIcon.Send,
            label = stringResource(R.string.composer_send),
            onClick = actions.onSend,
            tone = FooterTone.Main,
            enabled = hasText,
        )
    }
}
