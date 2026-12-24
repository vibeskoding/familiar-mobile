package com.vibeskoding.familiar.core.files

/** How much of a file changed. */
public sealed interface ChangeSize {
    public data class Lines(val added: Int, val removed: Int) : ChangeSize

    /** Git does not count the lines of a binary file. */
    public data object Binary : ChangeSize
}

private const val COUNT_FIELDS = 3
private const val NO_COUNT = "-"

/**
 * Reads the output of `git diff --numstat -z`: the size of every changed file by its new path. A renamed file has an
 * empty path in its record, and the old and the new one follow. A record without its end, which a byte cap leaves
 * behind, and an unknown one are skipped. An unmerged file has several records; the largest counts. O(n) time and
 * space.
 */
public fun parseGitCounts(output: String): Map<String, ChangeSize> {
    val records = output.split('\u0000')
    val sizes = HashMap<String, ChangeSize>()
    var at = 0
    // The last piece is what follows the last zero character: empty unless the output was cut.
    while (at < records.lastIndex) {
        val fields = records[at].split('\t', limit = COUNT_FIELDS)
        val renamed = fields.size == COUNT_FIELDS && fields.last().isEmpty()
        val pathAt = if (renamed) at + 2 else at
        val path = if (renamed) records[pathAt.coerceAtMost(records.lastIndex)] else fields.last()
        val size = sizeOf(fields)
        if (size != null && pathAt < records.lastIndex) sizes[path] = larger(sizes[path], size)
        at = pathAt + 1
    }
    return sizes
}

private fun sizeOf(fields: List<String>): ChangeSize? {
    if (fields.size < COUNT_FIELDS) return null
    val (added, removed) = fields
    return if (added == NO_COUNT && removed == NO_COUNT) {
        ChangeSize.Binary
    } else {
        added.toIntOrNull()?.let { plus -> removed.toIntOrNull()?.let { ChangeSize.Lines(plus, it) } }
    }
}

private fun larger(known: ChangeSize?, size: ChangeSize): ChangeSize =
    if (known is ChangeSize.Lines && size is ChangeSize.Lines && known.total >= size.total) known else size

private val ChangeSize.Lines.total: Long get() = added.toLong() + removed
