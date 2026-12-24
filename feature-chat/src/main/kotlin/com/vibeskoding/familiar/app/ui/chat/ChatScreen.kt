package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.ChatProblem
import com.vibeskoding.familiar.app.presentation.chat.ChatState
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.transcript.AgentId
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.Banner
import com.vibeskoding.familiar.ui.system.component.BannerSlot
import com.vibeskoding.familiar.ui.system.component.BannerTone
import com.vibeskoding.familiar.ui.system.component.DockedColumn
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.NoticeAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** What a person can do on the chat screen; [onAgents] shows the agents of the session and [onAgent] one of them. */
@Immutable
class ChatActions(
    val onBack: () -> Unit,
    val onRetry: () -> Unit,
    val onLoadOlder: () -> Unit,
    val onToggle: (String) -> Unit,
    val onOpenLink: (String) -> Unit,
    val onAgents: () -> Unit = {},
    val onAgent: (AgentId) -> Unit = {},
)

/**
 * What the screen gets from outside: [outgoing], which ends the list, and [below], which stands under it, are drawn by
 * other features; [now] is the time in milliseconds, [sent] how many messages went out from this phone and [writing]
 * the lines of a reply that the transcript does not hold yet.
 */
@Immutable
class ChatParts(
    val now: () -> Long,
    val outgoing: @Composable () -> Unit = {},
    val below: @Composable () -> Unit = {},
    val sent: () -> Int = { 0 },
    val writing: () -> List<String> = { emptyList() },
)

/** One conversation: its [title], the messages and, under them, the parts of the other features. */
@Composable
fun ChatScreen(
    title: String?,
    state: ChatState,
    actions: ChatActions,
    parts: ChatParts,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        val scroll = rememberTurnScroll()
        val sent = parts.sent()
        SideEffect { scroll.follow(sent) }
        // The bar is a second way to the button "Previous turn", so it needs no name of its own (US-140.3).
        val stepsBack = Modifier.pointerInput(scroll) { detectTapGestures { scroll.toPrevious() } }
        AppBar(title ?: stringResource(R.string.chat_untitled), stepsBack, onBack = actions.onBack)
        val problem = (state as? ChatState.Content)?.problem?.let { stringResource(textOf(it)) }
        val retry = NoticeAction(stringResource(R.string.chat_retry), actions.onRetry)
        BannerSlot(listOfNotNull(problem?.let { Banner(BannerTone.Warning, it, retry) }))
        // Half folded on a table, the messages end at the fold and the parts below stand under it (US-130.2).
        val dock: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth(), Alignment.TopCenter) {
                Column(Modifier.widthIn(max = CapTokens.content.toComposeDp())) { parts.below() }
            }
        }
        DockedColumn(Modifier.weight(1f), dock) {
            Box(Modifier.fillMaxSize(), Alignment.TopCenter) {
                when (state) {
                    ChatState.Loading -> Notice(stringResource(R.string.chat_loading))

                    is ChatState.Failed -> Problem(state.problem, actions.onRetry)

                    ChatState.Empty -> Empty(parts.outgoing)

                    is ChatState.Content -> ChatList(state, actions, scroll) {
                        WritingReply(parts.writing())
                        state.working?.let { WorkingLine(it, parts.now, actions.onAgents) }
                        parts.outgoing()
                    }
                }
            }
        }
    }
}

@Composable
private fun Empty(outgoing: @Composable () -> Unit) {
    Page {
        FamiliarText(stringResource(R.string.chat_empty_title), Modifier.semantics { heading() }, TextRole.Title)
        Notice(stringResource(R.string.chat_empty_body))
        outgoing()
    }
}

@Composable
private fun Problem(problem: ChatProblem, onRetry: () -> Unit) {
    Page {
        NoticeLine(
            text = stringResource(textOf(problem)),
            tone = NoticeTone.Error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            action = NoticeAction(stringResource(R.string.chat_retry), onRetry),
        )
    }
}

internal fun textOf(problem: ChatProblem): Int = when (problem) {
    ChatProblem.NotConnected -> R.string.chat_problem_not_connected
    ChatProblem.NotFound -> R.string.chat_problem_not_found
    ChatProblem.TooSlow -> R.string.chat_problem_too_slow
    ChatProblem.Other -> R.string.chat_problem_other
}

@Composable
private fun Page(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = CapTokens.content.toComposeDp())
            .fillMaxWidth()
            .padding(SpacingTokens.s4.toComposeDp()),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.gapSection.toComposeDp()),
    ) { content() }
}

@Composable
internal fun Notice(text: String, modifier: Modifier = Modifier) {
    FamiliarText(
        text = text,
        modifier = modifier.padding(SpacingTokens.s1.toComposeDp()),
        role = TextRole.Meta,
        colour = FamiliarTheme.palette.surface.foregroundMuted,
    )
}
