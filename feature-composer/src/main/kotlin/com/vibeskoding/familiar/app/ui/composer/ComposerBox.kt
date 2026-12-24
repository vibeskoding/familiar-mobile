package com.vibeskoding.familiar.app.ui.composer

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.then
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
import com.vibeskoding.familiar.app.presentation.composer.BoxKind
import com.vibeskoding.familiar.app.presentation.composer.ComposerControl
import com.vibeskoding.familiar.app.presentation.composer.composerControls
import com.vibeskoding.familiar.app.presentation.composer.shellRefusal
import com.vibeskoding.familiar.core.compose.OutboxState
import com.vibeskoding.familiar.core.compose.QueueBlock
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.driver.SessionMode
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
    val shell = input.shell
    val controls = composerControls(outbox, hasText)
    val canSend = hasText && (shell == null || shellRefusal(outbox) == null)
    val shape = RoundedCornerShape(ShapeTokens.box.toComposeDp())
    val edge = edgeOf(input.mode, focused)
    val width = if (focused) SpacingTokens.s1.toComposeDp() / 2 else Dp.Hairline
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface.surface.toColor(), shape)
            .border(width, edge.toColor(), shape)
            .padding(bottom = SpacingTokens.s1.toComposeDp()),
    ) {
        // The field gives way when the keyboard leaves little height, so the buttons are never pushed out.
        Column(Modifier.weight(1f, fill = false).padding(horizontal = SpacingTokens.edge.toComposeDp())) {
            shell?.let { ShellHead(it.computer, it.onLeave) }
            BoxField(input, fieldTexts(shell, outbox), actions, interaction) {
                if (canSend) (if (ComposerControl.Send in controls) actions.onSend else actions.onQueue)()
            }
            Notice(shell?.let { shellNotices(outbox, field.text, it.computer) }.orEmpty() + notices)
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
            tools()
            SendButtons(controls, canSend, actions, input.kind)
        }
    }
}

@Composable
private fun ColumnScope.BoxField(
    input: ComposerInput,
    texts: MessageFieldTexts,
    actions: ComposerActions,
    interaction: MutableInteractionSource,
    onEnter: () -> Unit,
) {
    val shell = input.shell
    val keys = if (shell == null) Modifier else Modifier.leavesShell(input.text, shell.onLeave)
    MessageField(
        state = input.text,
        texts = texts,
        enterSends = input.enterSends,
        onSend = onEnter,
        interaction = interaction,
        modifier = Modifier.weight(1f, fill = false).focusRequester(input.focus).then(keys),
        watch = remember(actions, shell == null) { if (shell == null) triggers(actions) else null },
    )
}

/** What the characters that open something else do in a message. */
private fun triggers(actions: ComposerActions): InputTransformation {
    val mention = MentionTrigger(actions.onMention)
    return actions.onShell?.let { ShellTrigger(it).then(mention) } ?: mention
}

@Composable
private fun fieldTexts(shell: ShellBox?, outbox: OutboxState): MessageFieldTexts = if (shell == null) {
    MessageFieldTexts(stringResource(R.string.composer_message), placeholder(outbox))
} else {
    MessageFieldTexts(
        label = stringResource(R.string.composer_shell_command),
        placeholder = stringResource(R.string.composer_shell_hint),
        kind = BoxKind.Shell,
    )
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
    val shell = stringResource(R.string.composer_shell_command)
    val model = stringResource(R.string.composer_model_and_effort)
    Box {
        FooterButton(FamiliarIcon.Add, stringResource(R.string.composer_add), onClick = { open = true })
        if (open) {
            FamiliarMenu(
                entries = listOfNotNull(
                    MenuEntry(UiAction.Mention, mention, onClick = { actions.onMention(null) }),
                    MenuEntry(UiAction.Command, model, onClick = actions.onModel),
                    actions.onShell?.let { MenuEntry(UiAction.OpenTerminal, shell, onClick = it) },
                ),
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

/**
 * The first of [notices], in one line; a tap shows a text that was cut. It is announced politely when it changes, so a
 * screen reader hears all of it without losing its place.
 */
@Composable
private fun Notice(notices: List<String>) {
    val text = notices.firstOrNull()
    val whole = stringResource(R.string.composer_show_more)
    var isOpen by remember(text) { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        text?.let {
            FamiliarText(
                text = it,
                modifier = Modifier.clickable(onClickLabel = whole) { isOpen = !isOpen },
                role = TextRole.Meta,
                colour = FamiliarTheme.palette.surface.foregroundMuted,
                maxLines = if (isOpen) Int.MAX_VALUE else 1,
            )
        }
    }
}

@Composable
private fun SendButtons(controls: Set<ComposerControl>, canSend: Boolean, actions: ComposerActions, kind: BoxKind) {
    if (ComposerControl.Stop in controls) {
        val label = stringResource(R.string.composer_stop)
        FooterButton(FamiliarIcon.Stop, label, actions.onStop, tone = FooterTone.Danger)
    }
    if (ComposerControl.Queue in controls) {
        FooterButton(FamiliarIcon.History, stringResource(queueLabel(kind)), actions.onQueue, enabled = canSend)
    }
    if (ComposerControl.Send in controls) {
        FooterButton(
            icon = FamiliarIcon.Send,
            label = stringResource(sendLabel(kind)),
            onClick = actions.onSend,
            tone = FooterTone.Main,
            enabled = canSend,
        )
    }
}

@StringRes
private fun queueLabel(kind: BoxKind): Int = when (kind) {
    BoxKind.Message -> R.string.composer_queue
    BoxKind.Shell -> R.string.composer_shell_queue
}

@StringRes
private fun sendLabel(kind: BoxKind): Int = when (kind) {
    BoxKind.Message -> R.string.composer_send
    BoxKind.Shell -> R.string.composer_shell_run
}
