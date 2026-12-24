package com.vibeskoding.familiar.app

private const val HEX_RADIX = 16

/**
 * Recognises an SSH connection in the platform's report of "cleartext" traffic. The report holds the first packet as a
 * hex dump, and an SSH client's first packet is its version line. Any other traffic without TLS stays a violation.
 */
internal object SshTraffic {
    /** A line of the dump: an offset such as `0x00000010` and up to 16 bytes. */
    private val dumpLine = Regex("""0x[0-9A-Fa-f]{8}((?: [0-9A-Fa-f]{2}){1,16})""")
    private const val VERSION_LINE = "SSH-2.0-"

    /** True when [violation] reports the first packet of an SSH connection. O(n) in the length of its message. */
    fun isBehind(violation: Throwable): Boolean = VERSION_LINE in firstPacketOf(violation.message.orEmpty())

    /** The bytes of the dump as Latin-1 text. */
    private fun firstPacketOf(report: String): String = dumpLine.findAll(report)
        .flatMap { it.groupValues[1].trim().split(' ') }
        .joinToString("") { it.toInt(HEX_RADIX).toChar().toString() }
}
