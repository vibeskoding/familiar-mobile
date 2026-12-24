package com.vibeskoding.familiar.core.terminal

/** A line longer than this is no question for a password; keeping more of it would only cost memory. */
private const val MAX_PROMPT_CHARS = 300

/** What sudo, ssh, su, passwd and gpg call the secret, in the languages they are most often translated to. */
private val SECRET_WORDS = listOf(
    "password", "passphrase", "passcode", "passwort", "kennwort", "wachtwoord", "mot de passe", "phrase de passe",
    "contrase\u00F1a", "senha", "kata sandi", "sandi", "\u043F\u0430\u0440\u043E\u043B\u044C",
    "\u5BC6\u7801", "\u5BC6\u78BC", "\u30D1\u30B9\u30EF\u30FC\u30C9", "\uC554\uD638",
)

private val PROMPT_ENDS = setOf(':', '\uFF1A')

/**
 * Whether [line], the text before the cursor, asks for a password: it names one and ends in a colon. The phone cannot
 * see that the computer stopped its echo, so this is a guess from the text. A wrong one costs a tap at most: the field
 * it opens can be closed, and what is typed goes to the same program either way. O(n), at most [MAX_PROMPT_CHARS].
 */
public fun asksForPassword(line: String): Boolean {
    val question = line.trimEnd()
    if (question.length > MAX_PROMPT_CHARS || question.lastOrNull() !in PROMPT_ENDS) return false
    return SECRET_WORDS.any { question.contains(it, ignoreCase = true) }
}

/**
 * The text a program printed since the last line started, which is what stands before the cursor of a program that
 * asks a plain question. A program that moves the cursor draws a screen of its own, so that starts the line again.
 * O(1) per character; it keeps at most one character more than a prompt can have.
 */
internal class PromptLine {
    private val line = StringBuilder()

    /**
     * Grows with every new line, so that the same question asked twice is two prompts, and with every character that
     * can be seen, so that a line that goes on after its question is not the prompt the person saw.
     */
    private var number = 0L

    val text: String get() = line.toString()

    /** The number of what the line says now when it asks for a password, else null. */
    val passwordPrompt: Long? get() = number.takeIf { asksForPassword(text) }

    fun print(codePoint: Int) {
        if (line.length <= MAX_PROMPT_CHARS) line.appendCodePointOf(codePoint)
        if (!codePoint.isBlank()) number++
    }

    fun restart() {
        line.clear()
        number++
    }
}

private fun Int.isBlank(): Boolean = this <= Char.MAX_VALUE.code && toChar().isWhitespace()
