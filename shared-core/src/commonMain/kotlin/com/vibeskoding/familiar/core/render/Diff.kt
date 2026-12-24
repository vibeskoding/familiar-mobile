package com.vibeskoding.familiar.core.render

/** What a line of a diff is; a note is a header or the place where unchanged lines were left out. */
public enum class DiffLineKind { Context, Added, Removed, Note }

/**
 * One line of a diff, ready to draw: [text] hides nothing. [number] is its place in the old file when it was removed
 * and in the new one otherwise, `null` when that is not known. [changed] are the words that differ from the line it
 * replaces or is replaced by.
 */
public data class DiffLine(
    val kind: DiffLineKind,
    val number: Int?,
    val text: VisibleText,
    val changed: TextMark? = null,
)

/** A run of changed [lines] with the lines around them; each starts with a space, `+` or `-`, as in a unified diff. */
public data class DiffHunk(val oldStart: Int?, val newStart: Int?, val lines: List<String>)

/** The text [before] became [after]; [start] is the number of its first line, `null` when that is not known. */
public data class TextEdit(val before: String, val after: String, val start: Int? = null)

/** How many lines a change [added] and [removed]. */
public data class DiffStat(val added: Int, val removed: Int) {
    public operator fun plus(other: DiffStat): DiffStat = DiffStat(added + other.added, removed + other.removed)
}

/** Unchanged lines that are kept on each side of an edit, as many as a unified diff has. */
private const val AROUND = 3
private const val ADDED = '+'
private const val REMOVED = '-'
private const val CONTEXT = ' '
private val SIGNS = setOf(ADDED, REMOVED, CONTEXT)

/** A note of the format itself, such as "No newline at end of file"; it is no line of either file. */
private const val REMARK = '\\'
private const val CARRIAGE_RETURN = "\r"
private val FILE_HEADERS = listOf("--- ", "+++ ")
private val HUNK_HEADER = Regex("""@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@.*""")

/** The number of digits of the longest line number in [lines], so every number can take the same room. O(lines). */
public fun numberWidth(lines: List<DiffLine>): Int = (lines.maxOfOrNull { it.number ?: 0 } ?: 0).toString().length

/** The lines of [hunks] of one file, with a note between two of them. O(characters). */
public fun diffLines(hunks: List<DiffHunk>): List<DiffLine> {
    val drawing = DiffDrawing(hunks.all { hunk -> hunk.lines.all { it.endsWith(CARRIAGE_RETURN) } })
    hunks.forEachIndexed { index, hunk ->
        if (index > 0) drawing.addNote("")
        drawing.startAt(hunk.oldStart, hunk.newStart)
        hunk.lines.forEach(drawing::add)
    }
    return drawing.finish()
}

/** What [hunks] add and remove. O(lines). */
public fun diffStat(hunks: List<DiffHunk>): DiffStat = DiffStat(
    added = hunks.sumOf { hunk -> hunk.lines.count { it.startsWith(ADDED) } },
    removed = hunks.sumOf { hunk -> hunk.lines.count { it.startsWith(REMOVED) } },
)

/**
 * This edit as one hunk. The lines both texts start and end with are unchanged and at most [AROUND] of them are kept on
 * each side; everything between is replaced as a whole. O(characters).
 */
public fun TextEdit.toHunk(): DiffHunk {
    val old = linesOf(before)
    val new = linesOf(after)
    val shortest = minOf(old.size, new.size)
    var head = 0
    while (head < shortest && old[head] == new[head]) head++
    var tail = 0
    while (tail < shortest - head && old[old.lastIndex - tail] == new[new.lastIndex - tail]) tail++
    val from = (head - AROUND).coerceAtLeast(0)
    val lines = old.subList(from, head).map { CONTEXT + it } +
        old.subList(head, old.size - tail).map { REMOVED + it } +
        new.subList(head, new.size - tail).map { ADDED + it } +
        new.subList(new.size - tail, new.size - tail + minOf(tail, AROUND)).map { CONTEXT + it }
    return DiffHunk(start?.plus(from), start?.plus(from), lines)
}

/** The lines of [text]; a line feed at its end ends the last one. */
private fun linesOf(text: String): List<String> =
    if (text.isEmpty()) emptyList() else text.removeSuffix("\n").split('\n')

/**
 * The lines of a unified [diff], as `git diff` prints it. The counts in the header of a hunk say where it ends, so a
 * removed line that starts with `--` is not taken for the header of a file. A text without a hunk header is read by
 * its signs alone. O(characters).
 */
public fun diffLines(diff: String): List<DiffLine> {
    val lines = linesOf(diff)
    val signed = lines.filter { it.firstOrNull() in SIGNS && !isFileHeader(it) }
    val drawing = DiffDrawing(signed.isNotEmpty() && signed.all { it.endsWith(CARRIAGE_RETURN) })
    val reader = UnifiedReader(drawing, hasHeaders = lines.any(HUNK_HEADER::matches))
    lines.forEach(reader::read)
    return drawing.finish()
}

/** Tells the lines of the files from those of the format. [oldLeft] and [newLeft] are still to come in a hunk. */
private class UnifiedReader(private val drawing: DiffDrawing, private val hasHeaders: Boolean) {
    private var oldLeft = 0
    private var newLeft = 0
    private val isInHunk get() = oldLeft > 0 || newLeft > 0

    fun read(line: String) {
        val header = if (isInHunk) null else HUNK_HEADER.matchEntire(line)
        val isOfFile = isInHunk || (!hasHeaders && !isFileHeader(line))
        when {
            header != null -> open(header)
            isOfFile && !line.startsWith(REMARK) -> add(line)
            else -> drawing.addNote(line)
        }
    }

    private fun open(header: MatchResult) {
        val (oldStart, oldCount, newStart, newCount) = header.destructured
        oldLeft = countOf(oldCount)
        newLeft = countOf(newCount)
        drawing.addNote(header.value)
        drawing.startAt(oldStart.toIntOrNull(), newStart.toIntOrNull())
    }

    private fun add(line: String) {
        if (!line.startsWith(ADDED)) oldLeft--
        if (!line.startsWith(REMOVED)) newLeft--
        drawing.add(line)
    }
}

private fun isFileHeader(line: String): Boolean = FILE_HEADERS.any(line::startsWith)

/** A header without a count means one line. */
private fun countOf(text: String): Int = if (text.isEmpty()) 1 else text.toIntOrNull() ?: Int.MAX_VALUE

/**
 * Collects the lines of a diff, counts them and marks the changed words of each run of changes. When every line ends
 * with a carriage return ([isDos]) it is the line ending of the file and not drawn; one in some lines only is a change
 * and is seen.
 */
private class DiffDrawing(private val isDos: Boolean) {
    private val lines = mutableListOf<DiffLine>()
    private var oldNumber: Int? = null
    private var newNumber: Int? = null

    fun startAt(old: Int?, new: Int?) {
        oldNumber = old
        newNumber = new
    }

    fun addNote(text: String) {
        lines += DiffLine(DiffLineKind.Note, null, visibleText(text))
    }

    /** A [line] with its sign; one without a known sign is unchanged. */
    fun add(line: String) {
        val text = visibleText(line.drop(1).let { if (isDos) it.removeSuffix(CARRIAGE_RETURN) else it })
        when (line.firstOrNull()) {
            ADDED -> lines += DiffLine(DiffLineKind.Added, newNumber, text)
            REMOVED -> lines += DiffLine(DiffLineKind.Removed, oldNumber, text)
            else -> lines += DiffLine(DiffLineKind.Context, newNumber, text)
        }
        if (!line.startsWith(ADDED)) oldNumber = oldNumber?.inc()
        if (!line.startsWith(REMOVED)) newNumber = newNumber?.inc()
    }

    /** The lines, where the n-th removed line of a run is compared with the n-th added line after it. */
    fun finish(): List<DiffLine> {
        var start = 0
        while (start < lines.size) {
            val removed = endOfRun(start, DiffLineKind.Removed)
            val added = endOfRun(removed, DiffLineKind.Added)
            for (index in 0 until minOf(removed - start, added - removed)) markWords(start + index, removed + index)
            start = maxOf(added, start + 1)
        }
        return lines
    }

    private fun endOfRun(start: Int, kind: DiffLineKind): Int {
        var end = start
        while (end < lines.size && lines[end].kind == kind) end++
        return end
    }

    private fun markWords(old: Int, new: Int) {
        val (inOld, inNew) = changedWords(lines[old].text.text, lines[new].text.text)
        lines[old] = lines[old].copy(changed = inOld)
        lines[new] = lines[new].copy(changed = inNew)
    }
}
