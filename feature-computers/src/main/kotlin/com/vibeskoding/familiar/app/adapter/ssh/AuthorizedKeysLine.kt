package com.vibeskoding.familiar.app.adapter.ssh

import java.time.LocalDate
import java.util.Base64

private const val UNKNOWN_DEVICE = "phone"
private val NOT_IN_COMMENT = Regex("[^A-Za-z0-9._-]+")

/**
 * The `authorized_keys` line of this phone (US-003.2). `restrict` turns off every kind of forwarding and `pty` allows
 * only the terminal. The comment names the device and the day, so the user finds the line to delete later. The device
 * name is reduced to letters, digits, `.`, `_` and `-`: the line is pasted into a shell command.
 */
internal fun authorizedKeysLine(keyType: String, blob: ByteArray, device: String, created: LocalDate): String {
    val name = device.replace(NOT_IN_COMMENT, "-").trim('-').ifEmpty { UNKNOWN_DEVICE }
    return "restrict,pty $keyType ${Base64.getEncoder().encodeToString(blob)} familiar@$name $created"
}
