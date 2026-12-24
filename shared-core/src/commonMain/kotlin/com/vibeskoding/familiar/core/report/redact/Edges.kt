package com.vibeskoding.familiar.core.report.redact

private const val OCTET = """(?:25[0-5]|2[0-4]\d|1?\d?\d)"""

/** Every address, also one that starts inside another. */
private val everyAddress = compilePattern(SharedSyntax("""(?=((?:$OCTET\.){3}$OCTET))""", false).portable())

/** Not at the end of an address: more digits, or a dot and a digit. */
private val moreNumber = Regex("""\.?[0-9]""")

/** A port behind a dot (`10.20.30.40.22`), not the fifth part of a longer dotted number. */
private val dotPort = Regex("""\.[0-9]{1,5}(?!\.?[0-9])""")
private const val LAST_OCTET_DIGITS = 3

/**
 * The user and host names of [device] and every IPv4 address, where a seam counts as a boundary at either end: two
 * pieces of noise can join at one place and have to separate at another, which no form reads. An address may end in a
 * dot port. O(length x length of a name).
 */
internal fun atEdges(form: FormText, device: OwnDevice): List<Taken> {
    val names = device.hostNames.map { it to "[host]" } + (device.user to "[user]")
    return names.filter { (name, _) -> name.length >= MIN_NAME }.flatMap { (name, mark) -> namesIn(form, name, mark) } +
        addressesIn(form)
}

private fun namesIn(form: FormText, name: String, mark: String): List<Taken> = buildList {
    compilePattern("(?=(${literally(name)}))", ignoreCase = true).eachIn(form.text) { found ->
        val end = found.start + name.length
        val isWhole = (form.isOpen(found.start) || !form.text[found.start - 1].isAsciiWord()) &&
            (form.isOpen(end) || !form.text[end].isAsciiWord())
        if (isWhole) add(form.taken(found.start, end, mark))
    }
}

private fun addressesIn(form: FormText): List<Taken> = buildList {
    everyAddress.eachIn(form.text) { found ->
        if (form.isOpen(found.start) || !form.text.endsInNumber(found.start)) {
            endOfAddress(form, found.start + found.group(1).length)?.let { add(form.taken(found.start, it, "[ip]")) }
        }
    }
}

/** Where the address ends that reads until [longest]: its last part is shorter when a seam stands inside its digits. */
private fun endOfAddress(form: FormText, longest: Int): Int? {
    val text = form.text
    return (longest downTo longest - LAST_OCTET_DIGITS + 1)
        .takeWhile { text[it - 1] != '.' }
        .firstOrNull { form.isOpen(it) || !moreNumber.matchesAt(text, it) || dotPort.matchesAt(text, it) }
}

private fun FormText.isOpen(index: Int): Boolean = index <= 0 || index >= text.length || isSeam(index)

/** True for `1.` and `1` in front of [index], false for a dot that ends a word. */
private fun String.endsInNumber(index: Int): Boolean {
    val last = if (getOrNull(index - 1) == '.') index - 2 else index - 1
    return getOrNull(last) in '0'..'9'
}

internal fun Char.isAsciiWord(): Boolean = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'
