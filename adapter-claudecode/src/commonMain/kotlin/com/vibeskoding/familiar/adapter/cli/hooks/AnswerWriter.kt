package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.PersonAnswer
import com.vibeskoding.familiar.core.approval.RequestContent
import com.vibeskoding.familiar.host.security.AnswerKey
import kotlinx.serialization.json.JsonPrimitive

/**
 * What the hook is asked to print. [token] names the form of [output], which the hook checks. [changedInput] is the
 * tool input that [output] carries, for a question or a plan.
 */
internal data class AnswerText(val key: AnswerKey, val token: String, val output: String, val changedInput: String?)

/** Writes the answers in the form of the hook protocol (host-package/README.md). Pure; O(size of the request). */
internal object AnswerWriter {
    private const val START =
        """{"hookSpecificOutput":{"hookEventName":"PermissionRequest","decision":{"behavior":"""
    private const val END = "}}}"
    private const val ANSWERS_KEY = "\"answers\""

    /** The text for [answer], or null when it does not fit [request]: then nothing is signed and nothing is sent. */
    fun write(request: ApprovalRequest, answer: PersonAnswer): AnswerText? = when (answer) {
        PersonAnswer.AllowOnce -> request.toolOnly { approve("allow", "\"allow\"") }

        PersonAnswer.AlwaysAllow -> request.toolOnly {
            proposal?.let { approve("always", """"allow","updatedPermissions":${it.raw}""") }
        }

        PersonAnswer.Deny -> AnswerText(AnswerKey.Deny, "deny", output = "", changedInput = null)

        is PersonAnswer.DenyWithReason -> answer.reason.takeIf { it.isNotBlank() }
            ?.let { approve("deny", """"deny","message":${JsonPrimitive(it)}""") }

        is PersonAnswer.Answers -> (request.content as? RequestContent.Questions)
            ?.takeIf { it.isAnsweredBy(answer) }
            ?.let { withAnswers(request.input, answer.byQuestion) }
            ?.let(::changed)

        PersonAnswer.ApprovePlan -> (request.content as? RequestContent.Plan)?.let { changed(request.input) }
    }

    private fun ApprovalRequest.toolOnly(text: ApprovalRequest.() -> AnswerText?): AnswerText? = when (content) {
        is RequestContent.Tool, is RequestContent.Edit, is RequestContent.NewContent -> text()
        is RequestContent.Questions, is RequestContent.Plan -> null
    }

    private fun approve(token: String, decision: String) =
        AnswerText(AnswerKey.Approve, token, "$START$decision$END", changedInput = null)

    private fun changed(input: String) =
        AnswerText(AnswerKey.Approve, "answer", """$START"allow","updatedInput":$input$END""", input)

    /** Every question has an answer, and nothing else is answered. */
    private fun RequestContent.Questions.isAnsweredBy(answer: PersonAnswer.Answers): Boolean =
        questions.map { it.text }.toSet() == answer.byQuestion.keys && answer.byQuestion.values.all { it.isNotBlank() }

    /** The tool input as it was written, with the answers as its last member. */
    private fun withAnswers(input: String, answers: Map<String, String>): String? {
        val kept = jsonMembers(input)?.filter { it.key != ANSWERS_KEY } ?: return null
        val written = answers.map { (question, label) -> memberOf(question, label) }
        return written(kept + JsonMember(ANSWERS_KEY, written(written)))
    }

    private fun memberOf(name: String, text: String) =
        JsonMember(JsonPrimitive(name).toString(), JsonPrimitive(text).toString())

    private fun written(members: List<JsonMember>): String =
        members.joinToString(",", "{", "}") { "${it.key}:${it.value}" }
}
