package com.vibeskoding.familiar.core.files

private fun digitsEnd(text: String, from: Int): Int {
    var end = from
    while (end < text.length && text[end] in '0'..'9') end++
    return end
}

/** Compares two runs of digits as numbers of any length, without parsing them. */
private fun compareDigits(first: String, second: String): Int {
    val left = first.trimStart('0')
    val right = second.trimStart('0')
    return if (left.length != right.length) left.length.compareTo(right.length) else left.compareTo(right)
}

/** Compares without case, numbers by value, so `file2` comes before `file10`. */
private fun compareNaturally(first: String, second: String): Int {
    var left = 0
    var right = 0
    var order = 0
    while (order == 0 && left < first.length && right < second.length) {
        val leftEnd = digitsEnd(first, left)
        val rightEnd = digitsEnd(second, right)
        if (leftEnd > left && rightEnd > right) {
            order = compareDigits(first.substring(left, leftEnd), second.substring(right, rightEnd))
            left = leftEnd
            right = rightEnd
        } else {
            order = first[left++].lowercaseChar().compareTo(second[right++].lowercaseChar())
        }
    }
    return if (order != 0) order else (first.length - left).compareTo(second.length - right)
}

/**
 * The order of file names in the Explorer: natural and without case; names that differ only in case or in leading
 * zeros keep a fixed order. O(n) time for names of length n.
 */
public val fileNameOrder: Comparator<String> = Comparator(::compareNaturally).then(naturalOrder())
