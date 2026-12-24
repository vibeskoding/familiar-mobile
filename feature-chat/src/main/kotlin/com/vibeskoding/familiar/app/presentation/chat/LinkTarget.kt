package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.oneLineText
import com.vibeskoding.familiar.core.render.visibleText
import java.net.IDN
import java.net.URI
import java.net.URISyntaxException

/**
 * Where a link really leads. [shown] is its address as written, with every hidden character as an escape. A link opens
 * only when it is [Web]: anything else could start another app, or lead elsewhere than it seems to (SR-27).
 */
sealed interface LinkTarget {
    val shown: String

    /** Opens [address], whose [host] is in the form the network uses, so a look-alike letter shows. */
    data class Web(override val shown: String, val address: String, val host: String) : LinkTarget

    data class Other(override val shown: String) : LinkTarget
}

/** Scheme, host, port and the rest. An account before the host (`good.com@evil.com`) only ever misleads: no match. */
private val WEB_ADDRESS = Regex("""(?i)(https?)://([^/?#\\:@]+)(:\d{1,5})?([/?#].*)?""")

private const val LONGEST_HOST = 253
private const val HOST_RULES = IDN.ALLOW_UNASSIGNED or IDN.USE_STD3_ASCII_RULES

/**
 * Names of 1 to 63 letters, digits and inner hyphens, joined by dots. The last one is not a number, except in a
 * complete IPv4 address: a browser reads `2130706433` or `0x7f.1` as another address than the one shown.
 */
private val HOST_NAME = Regex("""(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)*[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?""")
private val IPV4 = Regex("""(?:(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)(?:\.(?!$)|$)){4}""")

/** What the link target [written] is. O(length). */
internal fun linkTarget(written: String): LinkTarget {
    val seen = visibleText(written)
    val parts = WEB_ADDRESS.matchEntire(written)?.takeIf { seen.marks.isEmpty() && written.none(Char::isWhitespace) }
    val web = parts?.destructured?.let { (scheme, name, port, rest) ->
        networkName(name)
            ?.let { host -> LinkTarget.Web(seen.text, "${scheme.lowercase()}://$host$port$rest", host) }
            ?.takeIf { hostIn(it.address) == it.host }
    }
    // What can only be copied is one line, so no paste of it starts a command of its own.
    return web ?: LinkTarget.Other(oneLineText(written))
}

/**
 * [host] in ASCII (punycode for every other letter), or `null` when it cannot be the name of a computer. The rules
 * refuse what only becomes a separator on the way, like a full-width `@`.
 */
@Suppress("SwallowedException") // reason: the only thing to say about such a name is that it is none
private fun networkName(host: String): String? = try {
    IDN.toASCII(host, HOST_RULES).lowercase()
        .takeIf { it.length <= LONGEST_HOST && (HOST_NAME.matches(it) || IPV4.matches(it)) }
} catch (_: IllegalArgumentException) {
    null
}

/** The host a second, independent reader finds in [address]: what is shown must be what opens. */
@Suppress("SwallowedException") // reason: an address the platform cannot read is not opened
private fun hostIn(address: String): String? = try {
    URI(address).takeIf { it.rawUserInfo == null }?.host
} catch (_: URISyntaxException) {
    null
}

private const val CUT = "\u2026"

/** [text] in at most [limit] characters, cut in the middle, because both ends of an address tell where it leads. */
internal fun shortenedInTheMiddle(text: String, limit: Int): String {
    if (text.length <= limit) return text
    val kept = limit - CUT.length
    val head = (kept + 1) / 2
    val tail = text.length - kept / 2
    val start = if (text[head - 1].isHighSurrogate()) head - 1 else head
    val end = if (text[tail].isLowSurrogate()) tail + 1 else tail
    return text.substring(0, start) + CUT + text.substring(end)
}
