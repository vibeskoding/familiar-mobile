package com.vibeskoding.familiar.core.compose

/**
 * Stored form of an [OutgoingPrompt]: its fields in a fixed order, each written as `length:text`, so any text is kept
 * byte for byte without escapes. [decode] gives null for anything [encode] did not write. O(length) both ways.
 */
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
        return buildString {
            (head + prompt.attachmentPaths).forEach { append(it.length).append(MARK).append(it) }
        }
    }

    /** The message stored as [stored], or null when it cannot be read. */
    public fun decode(stored: String): OutgoingPrompt? {
        val fields = fieldsOf(stored)?.takeIf { it.size >= HEAD_FIELDS && it.first() == VERSION } ?: return null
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

    private fun fieldsOf(stored: String): List<String>? {
        val fields = mutableListOf<String>()
        var at = 0
        while (at < stored.length) {
            val mark = stored.indexOf(MARK, at)
            val length = if (mark < 0) null else stored.substring(at, mark).toIntOrNull()
            if (length == null || length < 0 || length > stored.length - mark - 1) return null
            fields += stored.substring(mark + 1, mark + 1 + length)
            at = mark + 1 + length
        }
        return fields
    }

    private inline fun <reified E : Enum<E>> named(name: String): E? = enumValues<E>().find { it.name == name }

    private const val VERSION = "1"
    private const val MARK = ':'
    private const val HEAD_FIELDS = 9
}
