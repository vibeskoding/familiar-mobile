package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.adapter.cli.string
import com.vibeskoding.familiar.core.approval.ApprovalRequest
import com.vibeskoding.familiar.core.approval.DecisionKind
import com.vibeskoding.familiar.core.approval.InputField
import com.vibeskoding.familiar.core.approval.PendingDecision
import com.vibeskoding.familiar.core.approval.RequestContent
import com.vibeskoding.familiar.core.approval.RequestOrigin
import com.vibeskoding.familiar.core.approval.TextEdit
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.model.isSessionUuid
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.core.signing.hex
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

internal const val QUESTION_TOOL = "AskUserQuestion"
internal const val PLAN_TOOL = "ExitPlanMode"

/** Where a request came from: the computer, its [id] in the spool and the time the phone uses for it. */
public data class RequestTicket(val computerId: Long, val id: String, val receivedAtMillis: Long)

/**
 * Reads the bytes of one request (TE-50). Null means that this request gets no card and is answered in the terminal: it
 * is too large, not UTF-8, not JSON, has a name twice, or lacks something the answer needs. O(n).
 */
public class RequestReader(private val sha256: Sha256) {
    public fun read(ticket: RequestTicket, bytes: ByteArray): ApprovalRequest? {
        val members = textOf(bytes)?.let(::jsonMembers)?.associate { it.key.trim('"') to it.value } ?: return null
        val session = stringOf(members["session_id"])
            ?.takeIf(::isSessionUuid)
            ?.let { SessionId.parse(it.lowercase()).getOrNull() }
        val tool = stringOf(members["tool_name"])?.takeIf { it.isNotEmpty() }
        val input = members["tool_input"]?.takeIf { it.startsWith('{') }
        return if (session == null || tool == null || input == null) {
            null
        } else {
            val asked = Asked(tool, input, members)
            asked.request(ticket, SessionRef(ticket.computerId, session), sha256.hex(bytes))
        }
    }

    private fun textOf(bytes: ByteArray): String? = try {
        if (bytes.size > MAX_REQUEST_BYTES) null else bytes.decodeToString(throwOnInvalidSequence = true)
    } catch (_: CharacterCodingException) {
        null
    }

    public companion object {
        /** Longest request that becomes a card; the hook has the same bound (the plan's proposal P-04). */
        public const val MAX_REQUEST_BYTES: Int = 262_144
    }
}

private fun stringOf(raw: String?): String? = raw?.let(Json::parseToJsonElement).string()

/** One request whose frame is sound. */
private class Asked(private val tool: String, private val input: String, private val members: Map<String, String>) {
    private val fields = Json.parseToJsonElement(input) as? JsonObject ?: JsonObject(emptyMap())

    fun request(ticket: RequestTicket, session: SessionRef, hash: String): ApprovalRequest? {
        val content = content() ?: return null
        val kind = when (content) {
            is RequestContent.Questions -> DecisionKind.Question
            is RequestContent.Plan -> DecisionKind.PlanReview
            is RequestContent.Tool, is RequestContent.Edit, is RequestContent.NewContent -> DecisionKind.Approval
        }
        return ApprovalRequest(
            decision = PendingDecision(ticket.id, session, kind, tool, ticket.receivedAtMillis),
            hash = hash,
            tool = tool,
            origin = RequestOrigin(stringOf(members["cwd"]), stringOf(members["permission_mode"]), agent()),
            content = content,
            input = input,
            fields = jsonMembersOfInput(),
            proposal = if (kind == DecisionKind.Approval) {
                ProposalReader.read(members["permission_suggestions"])
            } else {
                null
            },
        )
    }

    private fun agent(): String? = stringOf(members["agent_id"])?.let { stringOf(members["agent_type"]) ?: it }

    private fun jsonMembersOfInput(): List<InputField> =
        fields.map { (name, value) -> InputField(name, value.string() ?: value.toString()) }

    private fun text(name: String): String? = fields[name].string()

    /** The view of a known tool, or the plain one. Null only when a question or a plan cannot be shown. */
    private fun content(): RequestContent? = when (tool) {
        QUESTION_TOOL -> QuestionReader.read(fields)
        PLAN_TOOL -> text("plan")?.let { RequestContent.Plan(it, setOf("plan")) }
        "Edit" -> edit(listOf(fields), EDIT_FIELDS)
        "MultiEdit" -> (fields["edits"] as? JsonArray).orEmpty().let { edit(it, if (areOnlyTexts(it)) LIST else NONE) }
        "Write" -> written()
        else -> plain()
    }

    private fun plain() = RequestContent.Tool(TARGET_FIELDS.firstNotNullOfOrNull(::text))

    /** True when the edits have no part beside the two texts that the card shows. */
    private fun areOnlyTexts(items: List<JsonElement>) = items.all { (it as? JsonObject)?.keys == EDIT_FIELDS }

    private fun edit(items: List<JsonElement>, complete: Set<String>): RequestContent {
        val edits = items.mapNotNull(::editOf)
        val path = text("file_path")
        val sound = edits.isNotEmpty() && edits.size == items.size
        return if (path == null || !sound) plain() else RequestContent.Edit(path, edits, complete)
    }

    private fun editOf(item: JsonElement): TextEdit? {
        val before = (item as? JsonObject)?.get("old_string").string()
        val after = (item as? JsonObject)?.get("new_string").string()
        return if (before == null || after == null) null else TextEdit(before, after)
    }

    private fun written(): RequestContent = text("file_path")?.let(RequestContent::NewContent) ?: plain()

    private companion object {
        val EDIT_FIELDS = setOf("old_string", "new_string")
        val LIST = setOf("edits")
        val NONE = emptySet<String>()

        /** The field that names what a tool works on, best first. */
        val TARGET_FIELDS = listOf(
            "command", "file_path", "notebook_path", "path", "url", "pattern", "query", "skill", "prompt",
        )
    }
}
