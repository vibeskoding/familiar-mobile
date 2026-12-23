package com.vibeskoding.familiar.core.digest

import com.vibeskoding.familiar.core.text.isBlankJs

/** The verb of an undo prompt: fixed, not localised (the agent needs a stable word). */
internal const val UNDO_VERB: String = "undo"

/**
 * The prompt a click on option [index] of [question] sends: `{id}: {label}`. The agent supplies labels the user reads
 * on a
 * button, never a sentence to send. `null` when there is no such option or it is not clickable (a label that holds a
 * hidden character, see [DigestOption.safe]). O(label length).
 */
public fun answerText(question: DigestQuestion, index: Int): String? {
    val option = question.options.getOrNull(index)
    val clickable = option != null && isDigestId(question.id) && !option.label.isBlankJs() && !hasUnsafe(option.label)
    return if (clickable) "${question.id}: ${option.label}" else null
}

/** The prompt that undoes [decision]: `undo #{n}`; `null` when the decision is not undoable. */
public fun undoText(decision: DigestDecision): String? =
    if (decision.undoable && decision.n >= 1) "$UNDO_VERB #${decision.n}" else null
