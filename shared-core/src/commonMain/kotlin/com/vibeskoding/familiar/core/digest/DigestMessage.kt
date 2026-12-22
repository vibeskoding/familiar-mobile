package com.vibeskoding.familiar.core.digest

/**
 * The info string of a digest fence (exact, after trimming). A later major version is a new tag, so an old client draws
 * plain code.
 */
public const val DIGEST_FENCE_TAG: String = "familiar-digest"

/**
 * Where the items of a reply came from: a `familiar-digest` block (it wins even when unreadable), the numbered list, or
 * nowhere.
 */
public enum class MessageSource(public val key: String) {
    Fence("fence"),
    Text("text"),
    None("none"),
}

/** Why a block of a reply could not be used. */
public sealed interface BlockNote {
    /** `v` is an integer other than 1. */
    public data class OtherVersion(val version: Double) : BlockNote

    /** Not a digest: see [BlockResult.Unreadable]. */
    public data object Unreadable : BlockNote

    /** The fence never closed. */
    public data object Unclosed : BlockNote
}

/**
 * What one assistant reply holds: the items, the items dropped, the count of unknown kinds skipped, a note per block
 * that could not be used, and the [source].
 */
public data class DigestMessage(
    val items: List<DigestItem>,
    val invalid: List<InvalidItem>,
    val skipped: Int,
    val notes: List<BlockNote>,
    val source: MessageSource,
)

private val NOTHING = DigestMessage(emptyList(), emptyList(), 0, emptyList(), MessageSource.None)

/**
 * Reads one assistant reply (`null` is an empty reply): the fenced blocks whose info string is exactly `familiar-
 * digest`,
 * each read by [readDigestBlock]; a reply without such a block may carry a numbered "Decided for you" list, which gives
 * decisions only, never a question (a button guessed from prose is how a wrong answer gets sent). The same key in two
 * blocks of one reply: none of its items is kept. Never throws.
 *
 * One pass over the lines; the two cheap markers are searched first, so a reply with neither costs one scan. Time O(n),
 * space O(items + size of the largest block).
 */
public fun readDigestMessage(text: String?): DigestMessage {
    val source = text.orEmpty()
    val wantsBlock = DIGEST_FENCE_TAG in source
    val wantsList = mentionsDecidedHeading(source)
    if (!wantsBlock && !wantsList) return NOTHING
    val lines = splitLines(source)
    val scan = scanFences(lines)
    val blocks = scan.found.filter { it.info == DIGEST_FENCE_TAG }
    return when {
        blocks.isNotEmpty() -> readBlocks(blocks)
        wantsList -> NOTHING.copy(items = decidedItems(lines, scan.inside), source = MessageSource.Text)
        else -> NOTHING
    }
}

private fun readBlocks(blocks: List<Fence>): DigestMessage {
    val notes = ArrayList<BlockNote>()
    val invalid = ArrayList<InvalidItem>()
    val read = ArrayList<DigestItem>()
    var skipped = 0
    for (block in blocks) {
        if (!block.closed) {
            notes.add(BlockNote.Unclosed)
            continue
        }
        when (val result = readDigestBlock(block.body)) {
            is BlockResult.Items -> {
                invalid.addAll(result.invalid)
                skipped += result.skipped
                read.addAll(result.items)
            }

            is BlockResult.OtherVersion -> notes.add(BlockNote.OtherVersion(result.version))

            BlockResult.Unreadable -> notes.add(BlockNote.Unreadable)
        }
    }
    val uses = read.groupingBy { it.key }.eachCount()
    val (shared, kept) = read.partition { (uses[it.key] ?: 0) > 1 }
    shared.forEach { _ -> invalid.add(InvalidItem(-1, "key", InvalidReason.Duplicate)) }
    return DigestMessage(kept, invalid, skipped, notes, MessageSource.Fence)
}
