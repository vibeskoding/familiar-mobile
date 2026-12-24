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

/**
 * What a request is about, for the way the card draws it. The verbatim input is always in [ApprovalRequest.fields].
 *
 * Everything that is signed is on the card before it can be approved: a card lists every field that is not in
 * [completeFields].
 */
public sealed interface RequestContent {
    /** The input fields that this view shows with every part of them. A field with an unknown part is not in here. */
    public val completeFields: Set<String>

    /** Any tool; [target] is the short text of the title, such as the command or the address. */
    public data class Tool(val target: String?) : RequestContent {
        override val completeFields: Set<String> get() = emptySet()
    }

    /** An edit of the file [path]. */
    public data class Edit(val path: String, val edits: List<TextEdit>, override val completeFields: Set<String>) :
        RequestContent

    /** A new content of the file [path]; the content itself is one of the fields. */
    public data class NewContent(val path: String) : RequestContent {
        override val completeFields: Set<String> get() = emptySet()
    }

    public data class Questions(val questions: List<AgentQuestion>, override val completeFields: Set<String>) :
        RequestContent

    /** The plan [markdown] that waits for a review. */
    public data class Plan(val markdown: String, override val completeFields: Set<String>) : RequestContent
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
