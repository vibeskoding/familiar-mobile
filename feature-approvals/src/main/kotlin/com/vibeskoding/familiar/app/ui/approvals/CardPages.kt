package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.approvals.R
import com.vibeskoding.familiar.app.presentation.approvals.CardProblem
import com.vibeskoding.familiar.app.presentation.approvals.QuestionChoice
import com.vibeskoding.familiar.app.presentation.approvals.answersOf
import com.vibeskoding.familiar.core.approval.AgentQuestion
import com.vibeskoding.familiar.core.approval.CardDecision
import com.vibeskoding.familiar.core.approval.CardState
import com.vibeskoding.familiar.core.approval.ExpiryReason
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.ProposedRule
import com.vibeskoding.familiar.core.approval.RuleDestination
import com.vibeskoding.familiar.core.approval.RuleProposal
import com.vibeskoding.familiar.core.approval.cardLine
import com.vibeskoding.familiar.core.approval.cardText
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.CheckRow
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledField
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** A refusal with a text. An empty field is the plain refusal, which needs no check of the person (DEC-04). */
@Composable
internal fun ReasonPage(id: String, isPlan: Boolean, free: Boolean, actions: CardActions, onCancel: () -> Unit) {
    val reason = rememberFieldOf(id)
    val label = if (isPlan) R.string.approvals_feedback_label else R.string.approvals_reason_label
    val deny = if (isPlan) R.string.approvals_keep_planning else R.string.approvals_deny
    LabelledField(reason, FieldTexts(stringResource(label)))
    ButtonPair(
        first = PairButton(stringResource(R.string.approvals_cancel), enabled = true, onCancel),
        second = PairButton(stringResource(deny), free) {
            val text = reason.text.toString().trim()
            actions.onAnswer(if (text.isEmpty()) PersonAnswer.Deny else PersonAnswer.DenyWithReason(text))
        },
    )
}

/** The text field of one card: another card never starts with the words of the last one. */
@Composable
private fun rememberFieldOf(id: String): TextFieldState = key(id) { rememberTextFieldState() }

/** Rows of the rule list that show at once; the rest scrolls. */
private const val RULE_ROWS = 6
internal const val RULES_TAG: String = "approvals-rules"

/**
 * Every rule of the proposal, below the place where it would be kept. The first button is the way back; the second one
 * works only after the last rule was on the screen.
 */
@Composable
internal fun AlwaysPage(proposal: RuleProposal, free: Boolean, actions: CardActions, onCancel: () -> Unit) {
    FamiliarText(stringResource(R.string.approvals_always_title))
    val lines = proposal.places.flatMap { place ->
        listOf(placeText(place.destination) to false) + place.rules.map { ruleText(it) to true }
    }
    val list = key(proposal.raw) { rememberLazyListState() }
    var read by rememberSaveable(proposal.raw) { mutableStateOf(false) }
    ReadToEnd(list, proposal) { read = true }
    LazyColumn(Modifier.heightIn(max = readingBoxHeight(RULE_ROWS)).testTag(RULES_TAG), list) {
        itemsIndexed(lines, key = { index, _ -> index }) { _, (text, isRule) ->
            if (isRule) FamiliarText(text, role = TextRole.Code) else Muted(text)
        }
    }
    ButtonPair(
        first = PairButton(stringResource(R.string.approvals_cancel), enabled = true, onCancel),
        second = PairButton(stringResource(R.string.approvals_always_confirm), free && read) {
            actions.onAnswer(PersonAnswer.AlwaysAllow)
        },
        weight = ButtonWeight.Danger,
    )
}

@Composable
private fun placeText(destination: RuleDestination): String = stringResource(
    when (destination) {
        RuleDestination.Session -> R.string.approvals_place_session
        RuleDestination.LocalSettings -> R.string.approvals_place_local
        RuleDestination.ProjectSettings -> R.string.approvals_place_project
        RuleDestination.UserSettings -> R.string.approvals_place_user
    },
)

@Composable
private fun ruleText(rule: ProposedRule): String = when (rule) {
    is ProposedRule.EveryUse -> stringResource(R.string.approvals_rule_every, cardLine(rule.tool))
    is ProposedRule.Folder -> stringResource(R.string.approvals_rule_folder, cardLine(rule.path))
    is ProposedRule.Matching -> "${cardLine(rule.tool)}(${cardLine(rule.pattern)})"
}

private val choicesSaver = listSaver<SnapshotStateList<QuestionChoice>, List<String>>(
    save = { all -> all.map { listOf(it.own) + it.labels } },
    restore = { all -> all.map { QuestionChoice(it.drop(1).toSet(), it.first()) }.toMutableStateList() },
)

/** Whether the card takes an answer at all, and whether everything that would be signed was on the screen. */
internal class FormState(val free: Boolean, val mayAnswer: Boolean)

/** The questions with their options, and own words for each (US-036). */
@Composable
internal fun QuestionForm(id: String, questions: List<AgentQuestion>, form: FormState, actions: CardActions) {
    val choices = rememberSaveable(id, saver = choicesSaver) { questions.map { QuestionChoice() }.toMutableStateList() }
    questions.forEachIndexed { index, question ->
        val choice = choices[index]
        Column(verticalArrangement = Arrangement.spacedBy(SpacingTokens.s1.toComposeDp())) {
            question.header?.let { Muted(cardLine(it)) }
            FamiliarText(cardText(question.text).text)
            question.options.forEach { option ->
                CheckRow(
                    texts = RowTexts(cardLine(option.label), option.description?.let { cardText(it).text }),
                    checked = option.label in choice.labels,
                    onChange = { choices[index] = choice.toggled(question, option.label) },
                    enabled = form.free,
                )
            }
            OwnAnswer(id + index) { choices[index] = choices[index].copy(own = it) }
        }
    }
    val answers = answersOf(questions, choices)
    ButtonPair(
        first = PairButton(stringResource(R.string.approvals_skip), form.free) { actions.onAnswer(PersonAnswer.Deny) },
        second = PairButton(
            label = stringResource(R.string.approvals_send_answer),
            enabled = form.free && form.mayAnswer && answers != null,
        ) {
            answers?.let { actions.onAnswer(PersonAnswer.Answers(it)) }
        },
    )
}

/** "Something else…" turns into a field in its place. */
@Composable
private fun OwnAnswer(id: String, onChange: (String) -> Unit) {
    var open by rememberSaveable(id) { mutableStateOf(false) }
    if (open) {
        val field = rememberFieldOf(id)
        LabelledField(field, FieldTexts(stringResource(R.string.approvals_other_label)))
        LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect(onChange) }
    } else {
        CheckRow(RowTexts(stringResource(R.string.approvals_other)), checked = false, onChange = { open = true })
    }
}

/** What became of a closed card, or null while it is open. */
@Composable
internal fun closedText(state: CardState): String? = when (state) {
    CardState.Pending, CardState.Failed, is CardState.Sending -> null

    is CardState.AnsweredHere -> stringResource(
        when (state.decision) {
            CardDecision.Allowed -> R.string.approvals_state_allowed
            CardDecision.Denied -> R.string.approvals_state_denied
            CardDecision.Answered -> R.string.approvals_state_answered
        },
    )

    CardState.AnsweredOnComputer -> stringResource(R.string.approvals_state_computer)

    CardState.AnsweredElsewhere -> stringResource(R.string.approvals_state_elsewhere)

    is CardState.Expired -> stringResource(wordOf(state.why))
}

/** Why an answer was not sent, and what to do now. */
internal fun textOf(problem: CardProblem): Int = when (problem) {
    CardProblem.AlreadyAnswered -> R.string.approvals_error_not_open
    CardProblem.CardsOff -> R.string.approvals_error_cards_off
    CardProblem.DoesNotFit -> R.string.approvals_error_misfit
    CardProblem.KeyLost -> R.string.approvals_error_key
    CardProblem.LockedOut -> R.string.approvals_error_locked_out
    CardProblem.NoScreenLock -> R.string.approvals_error_not_set_up
    CardProblem.NotConfirmed -> R.string.approvals_error_cancelled
    CardProblem.NotSent -> R.string.approvals_error_host
    CardProblem.TooLong -> R.string.approvals_error_too_long
}

private fun wordOf(why: ExpiryReason): Int = when (why) {
    ExpiryReason.NoAnswer -> R.string.approvals_expired_no_answer
    ExpiryReason.TurnEnded -> R.string.approvals_expired_turn
    ExpiryReason.Refused -> R.string.approvals_expired_refused
    ExpiryReason.Unknown -> R.string.approvals_state_expired
}
