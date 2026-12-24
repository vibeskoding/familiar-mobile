package com.vibeskoding.familiar.core.computer

import com.vibeskoding.familiar.core.result.Outcome

private const val DEFAULT_PORT = 22
private const val MAX_PORT = 65_535

/** The longest texts the store holds (its `CHECK` constraints); a longer one is refused with a reason, never cut. */
private const val MAX_LABEL_LENGTH = 100
private const val MAX_HOST_LENGTH = 255
private const val MAX_USERNAME_LENGTH = 255

/** What the user typed in the Add computer form, untouched. */
public data class ComputerForm(
    val label: String = "",
    val host: String = "",
    val port: String = "",
    val username: String = "",
)

/** A field of the Add computer form. */
public enum class ComputerField { Label, Host, Port, Username }

/** Why a field of the form cannot be saved. */
public enum class FieldProblem {
    /** A required field is empty. */
    Missing,

    /** The address has a space, a scheme, a path or a user name in it. */
    NotAnAddress,

    /** The port is not a whole number from 1 to 65535. */
    NotAPort,

    /** The user name has a space or an invisible character in it. */
    NotAUsername,

    /** The text is longer than the app can store. */
    TooLong,
}

/** A form that can be saved: the label is never empty and the port is a number. */
public data class NewComputer(val label: String, val address: SshAddress)

/** What is wrong with a form, by field; never empty. */
public data class FormProblems(val byField: Map<ComputerField, FieldProblem>)

/** Characters that never occur in a host name or an IP address, but do in what people paste: a URL or `user@host`. */
private const val NOT_IN_ADDRESS = "/\\@?#'\"`<>|;&$(){}*!,="

/** Spaces around a typed value are never meant; keyboards add one after a suggestion. */
private fun String.cleaned(): String = trim()

private fun Char.isInvisibleOrSpace(): Boolean = isWhitespace() || isISOControl()

/** An IPv6 address may be typed in the brackets of a URL (`[::1]`); the brackets are not part of it. */
private fun unbracketed(host: String): String =
    if (host.startsWith('[') && host.endsWith(']')) host.substring(1, host.length - 1) else host

/** `name:port` is refused (the port has its own field); two or more colons are an IPv6 address. */
private fun isAddress(host: String): Boolean {
    val colons = host.count { it == ':' }
    return host.isNotEmpty() &&
        !host.startsWith('-') &&
        colons != 1 &&
        host.none { it.isInvisibleOrSpace() || it in NOT_IN_ADDRESS || it == '[' || it == ']' }
}

private fun hostProblem(typed: String): FieldProblem? = when {
    typed.isEmpty() -> FieldProblem.Missing
    typed.length > MAX_HOST_LENGTH -> FieldProblem.TooLong
    !isAddress(unbracketed(typed)) -> FieldProblem.NotAnAddress
    else -> null
}

private fun usernameProblem(typed: String): FieldProblem? = when {
    typed.isEmpty() -> FieldProblem.Missing
    typed.length > MAX_USERNAME_LENGTH -> FieldProblem.TooLong
    typed.any { it.isInvisibleOrSpace() } -> FieldProblem.NotAUsername
    else -> null
}

/** The typed port, 22 when left empty, or `null` when it is not a port. Only ASCII digits count, no sign. */
private fun portOf(typed: String): Int? = when {
    typed.isEmpty() -> DEFAULT_PORT
    typed.all { it in '0'..'9' } -> typed.toIntOrNull()?.takeIf { it in 1..MAX_PORT }
    else -> null
}

/**
 * Checks the form (US-001.1 to US-001.5): every problem is reported at once, one per field. An empty port is 22 and an
 * empty label becomes the address. O(n) in the length of the texts.
 */
public fun validateComputer(form: ComputerForm): Outcome<NewComputer, FormProblems> {
    val host = form.host.cleaned()
    val username = form.username.cleaned()
    val address = unbracketed(host)
    val label = form.label.cleaned().ifEmpty { address }
    val port = portOf(form.port.cleaned())
    val problems = buildMap {
        // An empty label takes the address, whose own problem is the one to show.
        if (form.label.isNotBlank() && label.length > MAX_LABEL_LENGTH) put(ComputerField.Label, FieldProblem.TooLong)
        hostProblem(host)?.let { put(ComputerField.Host, it) }
        if (port == null) put(ComputerField.Port, FieldProblem.NotAPort)
        usernameProblem(username)?.let { put(ComputerField.Username, it) }
    }
    return if (port == null || problems.isNotEmpty()) {
        Outcome.Failure(FormProblems(problems))
    } else {
        Outcome.Success(NewComputer(label.take(MAX_LABEL_LENGTH), SshAddress(address, port, username)))
    }
}

private const val IPV4_PARTS = 4
private const val TAILNET_FIRST = 100
private val TAILNET_SECOND = 64..127
private val IPV4_PART = 0..255

/** True for an address in `100.64.0.0/10`, the range Tailscale gives to computers (US-001.3). O(length). */
public fun isTailscaleAddress(typed: String): Boolean {
    val parts = typed.cleaned().split('.').map { part -> part.takeIf { it.all(Char::isAsciiDigit) }?.toIntOrNull() }
    return parts.size == IPV4_PARTS && parts.all { it != null && it in IPV4_PART } &&
        parts[0] == TAILNET_FIRST && parts[1].let { it != null && it in TAILNET_SECOND }
}

private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'
