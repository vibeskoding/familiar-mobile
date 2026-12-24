package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarMenu
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The message box: the text on top, one line of [notices] when there is something to say, and the buttons below. */
@Composable
internal fun ComposerBox(
    input: ComposerInput,
    outbox: OutboxState,
    notices: List<String>,
    actions: ComposerActions,
    modifier: Modifier = Modifier,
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
    val edge = if (focused) palette.accent.accent else palette.surface.border
    val width = if (focused) SpacingTokens.s1.toComposeDp() / 2 else Dp.Hairline
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface.surface.toColor(), shape)
            .border(width, edge.toColor(), shape)
            .padding(bottom = SpacingTokens.s1.toComposeDp()),
    ) {
        val texts = MessageFieldTexts(stringResource(R.string.composer_message), placeholder(outbox))
        Column(Modifier.padding(horizontal = SpacingTokens.edge.toComposeDp())) {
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
        }
        // The buttons stand as far from the side as from the bottom; their icons then line up with the text.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpacingTokens.s1.toComposeDp())
                .heightIn(min = ControlTokens.composerFooter.toComposeDp()),
            horizontalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AddMenu(actions)
            Spacer(Modifier.weight(1f))
            SendButtons(controls, hasText, actions)
        }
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
        outbox.typingBlock != null -> R.string.composer_hint_queue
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
