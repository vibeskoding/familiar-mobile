package com.vibeskoding.familiar.core.compose

/** Stores an [OutgoingPrompt] as a [TextList] of its fields. [decode] gives null for what [encode] did not write. */
public object OutgoingPromptCodec {
    /** [prompt] as text. */
    public fun encode(prompt: OutgoingPrompt): String {
        val head = listOf(
            VERSION,
            prompt.id,
            prompt.text,
            prompt.delivery.name,
            prompt.kind.name,
            prompt.hold.name,
            prompt.notSent?.name.orEmpty(),
            prompt.createdAtMillis.toString(),
            prompt.typedAtMillis?.toString().orEmpty(),
        )
        return TextList.encode(head + prompt.attachmentPaths)
    }

    /** The message stored as [stored], or null when it cannot be read. */
    public fun decode(stored: String): OutgoingPrompt? {
        val fields = TextList.decode(stored)?.takeIf { it.size >= HEAD_FIELDS && it.first() == VERSION } ?: return null
        val rest = fields.drop(1).iterator()
        val id = rest.next()
        val text = rest.next()
        val delivery = named<PromptDelivery>(rest.next())
        val kind = named<PromptKind>(rest.next())
        val hold = named<PromptHold>(rest.next())
        val reason = rest.next()
        val createdAt = rest.next().toLongOrNull()
        val typedAt = rest.next()
        val known = delivery != null && kind != null && hold != null && createdAt != null
        return if (!known) {
            null
        } else {
            OutgoingPrompt(
                id = id,
                text = text,
                attachmentPaths = rest.asSequence().toList(),
                delivery = delivery,
                kind = kind,
                hold = hold,
                notSent = named<NotSentReason>(reason),
                createdAtMillis = createdAt,
                typedAtMillis = typedAt.toLongOrNull(),
            )
        }
    }

    private inline fun <reified E : Enum<E>> named(name: String): E? = enumValues<E>().find { it.name == name }

    private const val VERSION = "1"
    private const val HEAD_FIELDS = 9
}
