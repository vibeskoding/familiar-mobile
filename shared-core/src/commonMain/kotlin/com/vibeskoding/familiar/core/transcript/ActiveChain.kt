package com.vibeskoding.familiar.core.transcript

/**
 * Where the line at the byte [offset] hangs in the tree of its conversation. Only a message of the person or a
 * compaction [canBranch]: the results of parallel tool calls hang beside each other without a rewind.
 */
public data class LineLink(val offset: Long, val id: String, val parentId: String?, val canBranch: Boolean)

/** The lines after the byte [after] and before the byte [before], which a rewind took out of the conversation. */
public data class RewoundRun(val after: Long, val before: Long) {
    public operator fun contains(offset: Long): Boolean = offset > after && offset < before
}

/**
 * Finds what a rewind left behind. The computer writes no mark for a rewind: the next message simply hangs on an older
 * line, and everything between the two is no longer part of the conversation (DEC-136). A message whose parent was
 * not read is taken to go on, so nothing is called rewound without proof.
 *
 * It takes the lines of one conversation in the order of the file. O(1) for each line, plus O(runs) for a message.
 */
public class ActiveChain {
    private val offsets = mutableMapOf<String, Long>()
    private var leaf: String? = null

    /** What was rewound so far, in the order of the file and without an overlap. */
    public var rewound: List<RewoundRun> = emptyList()
        private set

    public fun take(links: List<LineLink>): Unit = links.forEach { link ->
        val parent = link.parentId?.takeIf { link.canBranch && it != leaf }?.let(offsets::get)
        if (parent != null && rewound.none { parent in it }) {
            rewound = rewound.filter { it.after < parent } + RewoundRun(parent, link.offset)
        }
        offsets[link.id] = link.offset
        leaf = link.id
    }
}
