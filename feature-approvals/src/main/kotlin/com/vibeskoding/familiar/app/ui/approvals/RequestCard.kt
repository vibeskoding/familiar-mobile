package com.vibeskoding.familiar.app.ui.approvals

import android.os.SystemClock
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardProblem
import com.vibeskoding.familiar.app.presentation.approvals.CardUi
import com.vibeskoding.familiar.app.presentation.approvals.inputPieces
import com.vibeskoding.familiar.app.presentation.approvals.shortTarget
import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.RequestContent
import com.vibeskoding.familiar.core.approval.cardLine
import com.vibeskoding.familiar.core.approval.isOpen
import com.vibeskoding.familiar.core.design.ShapeTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.EntryWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.MenuEntry
import com.vibeskoding.familiar.ui.system.component.MoreActions
import com.vibeskoding.familiar.ui.system.icons.UiAction
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** What a card can ask for. The answer goes to the desk; nothing here decides anything. */
@Stable
internal class CardActions(
    val onAnswer: (PersonAnswer) -> Unit,
    val onOpenTerminal: () -> Unit,
    /** The page of the cards of the computer that asks: where a problem of its files or keys is repaired. */
    val onOpenCards: () -> Unit,
)

/** The parts of a card that replace its buttons while the person writes or confirms something more. */
internal enum class CardPage { Buttons, Reason, Always }

/**
 * One request, complete and verbatim (US-034). It draws only what it is given: the state comes from the desk,
 * with why the last answer was not sent. Every card has the same two buttons side by side (DEC-139); the only
 * colour is in the words of a problem. There is no swipe and no shortcut that answers.
 *
 * Every request has a composition of its own: when the next one takes the place of an answered one, nothing that the
 * person did to the last card, such as scrolling to its end, counts for the new one.
 */
@Composable
internal fun RequestCard(
    card: CardUi,
    actions: CardActions,
    modifier: Modifier = Modifier,
    now: () -> Long = SystemClock::uptimeMillis,
) = key(card.request.decision.id) { OneCard(card, actions, modifier, now) }

@Composable
private fun OneCard(card: CardUi, actions: CardActions, modifier: Modifier, now: () -> Long) {
    val request = card.request
    val press = remember { PressGate(now) }
    LaunchedEffect(card.state) { press.moved() }
    val gated = remember(actions, press) {
        CardActions(
            onAnswer = { answer -> press.pass { actions.onAnswer(answer) } },
            actions.onOpenTerminal,
            actions.onOpenCards,
        )
    }
    val edge = FamiliarTheme.palette.surface.border.toColor()
    val shape = RoundedCornerShape(ShapeTokens.box.toComposeDp())
    SecureSurface {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .border(SpacingTokens.s1.toComposeDp() / BORDER_SHARE, edge, shape)
                .watchPresses(press)
                .padding(SpacingTokens.padding.toComposeDp()),
            verticalArrangement = Arrangement.spacedBy(SpacingTokens.block.toComposeDp()),
        ) {
            if (card.state.isOpen) {
                CardBody(request, card.state, gated)
                Notice(card.state, card.problem, press.dropped)
                if (card.problem?.isRepairedOnTheCardsPage == true) {
                    FamiliarButton(stringResource(R.string.approvals_setup_again), actions.onOpenCards)
                }
            } else {
                ClosedBody(card)
            }
        }
    }
}

private val CardProblem.isRepairedOnTheCardsPage: Boolean
    get() = this == CardProblem.KeyLost || this == CardProblem.CardsOff

/** A quarter of the smallest space: the hairline of a card. */
internal const val BORDER_SHARE: Int = 4

@Composable
private fun ColumnScope.CardBody(request: ApprovalRequest, state: CardState, actions: CardActions) {
    val id = request.decision.id
    var page by rememberSaveable(id) { mutableStateOf(CardPage.Buttons) }
    var read by rememberSaveable(id) { mutableStateOf(false) }
    val free = state == CardState.Pending || state == CardState.Failed
    val content = request.content
    CardHead(request, menuOf(request, free, read, onPage = { page = it }))
    val proposal = request.proposal
    when {
        content is RequestContent.Questions -> {
            // What the form does not show, such as a part this version does not know, is read like an input.
            val rest = remember(request) { inputPieces(request) }
            if (rest.isNotEmpty()) InputReader(rest, onReadToEnd = { read = true })
            QuestionForm(id, content.questions, FormState(free, mayAnswer = read || rest.isEmpty()), actions)
        }

        // A rule is confirmed only for a request whose whole input was read, like allowing it once.
        page == CardPage.Always && proposal != null && read ->
            AlwaysPage(proposal, free, actions) { page = CardPage.Buttons }

        else -> {
            InputReader(remember(request) { inputPieces(request) }, onReadToEnd = { read = true })
            if (!read) Muted(stringResource(R.string.approvals_read_first))
            if (page == CardPage.Reason) {
                ReasonPage(id, content is RequestContent.Plan, free, actions) { page = CardPage.Buttons }
            } else {
                AnswerButtons(content is RequestContent.Plan, free, mayAllow = read, actions)
            }
        }
    }
}

/** What stands under ⋯. "Always allow" is there only when the computer itself proposed rules for this request. */
@Composable
private fun menuOf(
    request: ApprovalRequest,
    free: Boolean,
    read: Boolean,
    onPage: (CardPage) -> Unit,
): List<MenuEntry> {
    val content = request.content
    val isPlan = content is RequestContent.Plan
    val reason = if (isPlan) R.string.approvals_plan_feedback else R.string.approvals_deny_reason
    val deny = MenuEntry(UiAction.Deny, stringResource(reason), { onPage(CardPage.Reason) }, enabled = free)
    val always = MenuEntry(
        action = UiAction.Allow,
        label = stringResource(R.string.approvals_always),
        onClick = { onPage(CardPage.Always) },
        weight = EntryWeight.Danger,
        enabled = free && read,
    )
    return when {
        content is RequestContent.Plan -> listOf(deny, copyOf(content))
        content is RequestContent.Questions -> emptyList()
        request.proposal == null -> listOf(deny)
        else -> listOf(deny, always)
    }
}

/** Copies the plan as it is written: its own characters, never the marks that show them (DEC-227). */
@Composable
internal fun copyOf(plan: RequestContent.Plan): MenuEntry {
    val copy = rememberSensitiveCopy()
    val name = stringResource(R.string.approvals_plan_copy)
    return MenuEntry(UiAction.Copy, name, { copy(plan.markdown) })
}

@Composable
private fun CardHead(request: ApprovalRequest, menu: List<MenuEntry>) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            FamiliarText(titleOf(request), Modifier.semantics { heading() }, TextRole.Row, maxLines = 2)
            OriginLines(request)
        }
        MoreActions(menu)
    }
}

@Composable
internal fun titleOf(request: ApprovalRequest): String = when (val content = request.content) {
    is RequestContent.Edit -> stringResource(R.string.approvals_title_edit, shortTarget(content.path))
    is RequestContent.NewContent -> stringResource(R.string.approvals_title_write, shortTarget(content.path))
    is RequestContent.Plan -> stringResource(R.string.approvals_title_plan)
    is RequestContent.Questions -> shortTarget(content.questions.first().text)
    is RequestContent.Tool -> toolTitle(request.tool, content.target)
}

@Composable
private fun toolTitle(tool: String, target: String?): String = when {
    target == null -> cardLine(tool)
    tool == "Bash" -> stringResource(R.string.approvals_title_run, shortTarget(target))
    else -> stringResource(R.string.approvals_title_tool, cardLine(tool), shortTarget(target))
}

/** Refusing always works; allowing waits until the whole input was on the screen. */
@Composable
private fun AnswerButtons(isPlan: Boolean, free: Boolean, mayAllow: Boolean, actions: CardActions) {
    val deny = if (isPlan) R.string.approvals_keep_planning else R.string.approvals_deny
    val allow = if (isPlan) R.string.approvals_approve_plan else R.string.approvals_allow_once
    ButtonPair(
        first = PairButton(stringResource(deny), free) { actions.onAnswer(PersonAnswer.Deny) },
        second = PairButton(stringResource(allow), free && mayAllow) {
            actions.onAnswer(if (isPlan) PersonAnswer.ApprovePlan else PersonAnswer.AllowOnce)
        },
    )
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) {
    FamiliarText(text, modifier, TextRole.Meta, FamiliarTheme.palette.surface.foregroundMuted)
}

/** One line that says what happens to an open card, also to a screen reader. */
@Composable
private fun Notice(state: CardState, problem: CardProblem?, dropped: Boolean) {
    val text = when {
        state is CardState.Sending -> stringResource(R.string.approvals_sending)
        dropped -> stringResource(R.string.approvals_too_quick)
        problem != null -> return ErrorLine(stringResource(textOf(problem)))
        else -> return
    }
    Muted(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}
