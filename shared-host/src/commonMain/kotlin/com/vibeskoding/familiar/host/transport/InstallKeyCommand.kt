package com.vibeskoding.familiar.host.transport

/**
 * The one command that allows this phone on a computer, for a terminal of that computer (US-003.2). It adds one
 * line and leaves the others as they are, also when the last one has no line end. `umask 077` matters where new files
 * are group-writable by default (Ubuntu): sshd ignores such a file. The outer quotes make it one word in every shell,
 * fish and tcsh included. The line holds no single quote ([PhoneKeys] builds it from a fixed alphabet), and the double
 * quotes of a `from=` limit are escaped for the inner shell.
 */
public fun installKeyCommand(key: PhonePublicKey): String {
    val line = key.authorizedKeysLine.replace("\"", "\\\"")
    return """sh -c 'umask 077; mkdir -p ~/.ssh && printf "\n%s\n" "$line" >> ~/.ssh/authorized_keys'"""
}
