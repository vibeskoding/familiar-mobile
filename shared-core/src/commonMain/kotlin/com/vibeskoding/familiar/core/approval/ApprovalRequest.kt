package com.vibeskoding.familiar.core.approval

/** One field of a tool's input: its [name] and its [value] as text, both written by the agent and never cut. */
public data class InputField(val name: String, val value: String)

/** One replacement that an edit makes. */
public data class TextEdit(val before: String, val after: String)

/** One choice of a question. */
public data class QuestionOption(val label: String, val description: String?)

/** One question of the agent. The answer is sent back under [text]. */
public data class AgentQuestion(
    val text: String,
    val header: String?,
    val options: List<QuestionOption>,
    val multiple: Boolean,
)

/** What a request is about, for the way the card draws it. The verbatim input is always in [ApprovalRequest.fields]. */
public sealed interface RequestContent {
    /** Any tool; [target] is the short text of the title, such as the command or the address. */
    public data class Tool(val target: String?) : RequestContent

    /** An edit of the file [path]. */
    public data class Edit(val path: String, val edits: List<TextEdit>) : RequestContent

    /** [text] written as the whole content of the file [path]. */
    public data class NewContent(val path: String, val text: String) : RequestContent

    public data class Questions(val questions: List<AgentQuestion>) : RequestContent

    /** The plan [markdown] that waits for a review. */
    public data class Plan(val markdown: String) : RequestContent
}

/** Who asks: the folder, the permission mode and the sub-agent, each null when the computer did not say it. */
public data class RequestOrigin(val folder: String?, val mode: String?, val agent: String?)

/**
 * A request as the computer's program wrote it. Every text in it is untrusted. [hash] is the SHA-256 of the exact bytes
 * the phone read: the answer is signed over it, so an answer is only good for what the card showed. [input] is the tool
 * input exactly as written.
 */
public data class ApprovalRequest(
    val decision: PendingDecision,
    val hash: String,
    val tool: String,
    val origin: RequestOrigin,
    val content: RequestContent,
    val input: String,
    val fields: List<InputField>,
    val proposal: RuleProposal?,
)
