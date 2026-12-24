package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.visibleText
import java.net.IDN

/**
 * Where a link really leads. [shown] is its address as written, with every hidden character as an escape. A link opens
 * only when it is [Web]: anything else could start another app with text the agent chose (SR-27).
 */
sealed interface LinkTarget {
    val shown: String

    /** Opens [address], whose [host] is in the form the network uses, so a look-alike letter shows. */
    data class Web(override val shown: String, val address: String, val host: String) : LinkTarget

    data class Other(override val shown: String) : LinkTarget
}

/** Scheme, everything before the host, host, port, and the rest. A browser takes a backslash for a slash. */
private val WEB_ADDRESS = Regex("""(?i)(https?)://((?:[^/?#\\]*@)?)([^/?#\\:@]+)(:\d{1,5})?([/?#\\].*)?""")

/** What the link target [written] is. O(length). */
internal fun linkTarget(written: String): LinkTarget {
    val seen = visibleText(written)
    val parts = WEB_ADDRESS.matchEntire(written)?.takeIf { seen.marks.isEmpty() && written.none(Char::isWhitespace) }
    val web = parts?.destructured?.let { (scheme, account, name, port, rest) ->
        networkName(name)?.let { host -> LinkTarget.Web(seen.text, "$scheme://$account$host$port$rest", host) }
    }
    return web ?: LinkTarget.Other(seen.text)
}

/** [host] in ASCII (punycode for every other letter), or `null` when it cannot be the name of a computer. */
@Suppress("SwallowedException") // reason: the only thing to say about such a name is that it is none
private fun networkName(host: String): String? = try {
    IDN.toASCII(host, IDN.ALLOW_UNASSIGNED).lowercase().ifEmpty { null }
} catch (_: IllegalArgumentException) {
    null
}
