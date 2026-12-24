package com.vibeskoding.familiar.core.computer

/** The addresses Tailscale gives its devices (RFC 6598). */
public const val TAILSCALE_RANGE: String = "100.64.0.0/10"

private const val OPTIONS = "restrict,pty "
private const val IPV4_BYTES = 4
private const val IPV4_BITS = 32
private const val BYTE_MASK = 0xFF

/**
 * The network that the IPv4 [address] with a prefix of [prefix] bits belongs to, as `192.168.1.0/24`; null for
 * anything else, and for a prefix that would let every address in.
 */
public fun ipv4Network(address: ByteArray, prefix: Int): String? {
    if (address.size != IPV4_BYTES || prefix !in 1..IPV4_BITS) return null
    val bits = address.fold(0) { all, byte -> (all shl Byte.SIZE_BITS) or byte.toUByte().toInt() }
    val network = bits and (-1 shl (IPV4_BITS - prefix))
    val parts = (IPV4_BYTES - 1 downTo 0).map { (network ushr (it * Byte.SIZE_BITS)) and BYTE_MASK }
    return parts.joinToString(".") + "/$prefix"
}

/**
 * The key [line] that lets this phone in only from Tailscale and from [networks], which come from [ipv4Network]
 * (US-003.3). From anywhere else the computer refuses the key.
 */
public fun limitedKeyLine(line: String, networks: List<String>): String {
    val from = (listOf(TAILSCALE_RANGE) + networks).distinct().joinToString(",")
    return line.replaceFirst(OPTIONS, "restrict,pty,from=\"$from\" ")
}
