package com.vibeskoding.familiar.app.presentation.approvals

import com.vibeskoding.familiar.core.approval.AgentQuestion
import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.InputField
import com.vibeskoding.familiar.core.approval.PlanBlock
import com.vibeskoding.familiar.core.approval.PlanBlockKind
import com.vibeskoding.familiar.core.approval.RequestContent
import com.vibeskoding.familiar.core.approval.TextEdit
import com.vibeskoding.familiar.core.approval.cardLine
import com.vibeskoding.familiar.core.approval.cardText
import com.vibeskoding.familiar.core.approval.planBlocks
import com.vibeskoding.familiar.core.render.TextMark
import com.vibeskoding.familiar.core.render.textPieces

/** How one piece of the input is drawn. */
enum class PieceKind {
    FieldName,
    DescriptionName,
    BeforeName,
    AfterName,
    Text,
    Removed,
    Added,
    PlanHeadingLarge,
    PlanHeadingMedium,
    PlanHeadingSmall,
    PlanProse,
    PlanTable,
    PlanCode,
}

/**
 * A part of the input that a lazy list draws on its own. [text] hides nothing: see [cardText]. [hidden] is how many
 * characters of its source are shown as codes, on the first piece of that source. [copy] is the code of a block of a
 * plan exactly as written, also on its first piece.
 */
data class InputPiece(val kind: PieceKind, val text: String, val hidden: Int = 0, val copy: String? = null)

/** How one `\u` code of a visible text begins. */
private const val CODE_START = "\\u"

/** The field in which the agent explains itself; the card says who wrote it (US-034.1). */
private const val DESCRIPTION = "description"

/** The longest title; the whole text is always in the input below it. */
private const val TITLE_CHARS = 200

/**
 * What the reader of the card shows: the special view of an edit or a plan, and then every field that the view of the
 * request does not show completely (see [RequestContent.completeFields]). Nothing that is signed is left out, so an
 * unknown field of a new version of the computer's program is on the card, too. O(size of the input).
 */
fun inputPieces(request: ApprovalRequest): List<InputPiece> {
    val content = request.content
    val special = when (content) {
        is RequestContent.Edit -> content.edits.flatMap(::editPieces)
        is RequestContent.Plan -> planBlocks(content.markdown).flatMap(::planPieces)
        is RequestContent.NewContent, is RequestContent.Questions, is RequestContent.Tool -> emptyList()
    }
    return special + request.fields.filterNot { it.name in content.completeFields }.flatMap(::fieldPieces)
}

/** The whole input of a request that is over, where no form stands for the questions any more. */
fun wholeInput(request: ApprovalRequest): List<InputPiece> = when (request.content) {
    is RequestContent.Questions -> request.fields.flatMap(::fieldPieces)

    is RequestContent.Edit,
    is RequestContent.NewContent,
    is RequestContent.Plan,
    is RequestContent.Tool,
    -> inputPieces(request)
}

private fun editPieces(edit: TextEdit): List<InputPiece> =
    listOf(InputPiece(PieceKind.BeforeName, "")) + pieces(PieceKind.Removed, edit.before) +
        InputPiece(PieceKind.AfterName, "") + pieces(PieceKind.Added, edit.after)

private fun fieldPieces(field: InputField): List<InputPiece> {
    val kind = if (field.name == DESCRIPTION) PieceKind.DescriptionName else PieceKind.FieldName
    return listOf(InputPiece(kind, cardLine(field.name))) + pieces(PieceKind.Text, field.value)
}

/** A plan keeps its own characters; its blocks only choose how they look (DEC-227). */
private fun planPieces(block: PlanBlock): List<InputPiece> {
    val pieces = pieces(kindOf(block.kind), block.source)
    return listOf(pieces.first().copy(copy = block.code)) + pieces.drop(1)
}

private fun kindOf(kind: PlanBlockKind): PieceKind = when (kind) {
    PlanBlockKind.HeadingLarge -> PieceKind.PlanHeadingLarge
    PlanBlockKind.HeadingMedium -> PieceKind.PlanHeadingMedium
    PlanBlockKind.HeadingSmall -> PieceKind.PlanHeadingSmall
    PlanBlockKind.Prose -> PieceKind.PlanProse
    PlanBlockKind.Table -> PieceKind.PlanTable
    PlanBlockKind.Code -> PieceKind.PlanCode
}

/** At least one piece, also for an empty text. */
private fun pieces(kind: PieceKind, text: String): List<InputPiece> {
    val shown = cardText(text)
    val hidden = shown.marks.sumOf { countCodes(shown.text, it) }
    return textPieces(shown.text).mapIndexed { index, piece -> InputPiece(kind, piece, if (index == 0) hidden else 0) }
}

/** The codes within [mark]; neighbouring ones share a mark. */
private fun countCodes(text: String, mark: TextMark): Int =
    generateSequence(text.indexOf(CODE_START, mark.start)) { text.indexOf(CODE_START, it + 1) }
        .takeWhile { it >= 0 && it < mark.end }
        .count()

/** The short target of the title, on one line. */
fun shortTarget(text: String): String {
    val line = cardLine(text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().trim())
    return if (line.length <= TITLE_CHARS) line else line.take(TITLE_CHARS).dropLastWhile(Char::isHighSurrogate) + "…"
}

/** What the person chose for one question so far. */
data class QuestionChoice(val labels: Set<String> = emptySet(), val own: String = "") {
    /** The answer as it goes back: the labels in the order of the question, then the own words. Null when empty. */
    fun answer(question: AgentQuestion): String? {
        val chosen = question.options.map { it.label }.filter { it in labels }
        return (chosen + own.trim()).filter { it.isNotEmpty() }.joinToString(", ").ifEmpty { null }
    }

    /** After a tap on [label]: one of several, or the only one. */
    fun toggled(question: AgentQuestion, label: String): QuestionChoice = when {
        question.multiple -> copy(labels = if (label in labels) labels - label else labels + label)
        else -> QuestionChoice(labels = setOf(label))
    }
}

/** The answers per question text, or null while one question has none (US-036.3). */
fun answersOf(questions: List<AgentQuestion>, choices: List<QuestionChoice>): Map<String, String>? {
    val answers = questions.mapIndexedNotNull { index, question ->
        choices.getOrNull(index)?.answer(question)?.let { question.text to it }
    }
    return answers.toMap().takeIf { it.size == questions.size && it.isNotEmpty() }
}
