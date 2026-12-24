package com.vibeskoding.familiar.host.transport

/**
 * The one command that allows this phone on a computer, for a terminal of that computer (US-003.2). It only adds a line:
 * existing lines stay as they are, also when the last one has no line end. `umask 077` matters where new files are
 * group-writable by default (Ubuntu): sshd ignores such a file. The outer quotes make it one word in every shell, fish
 * and tcsh included; the line itself holds no quote ([PhoneKeys] builds it from a fixed alphabet).
 */
public fun installKeyCommand(key: PhonePublicKey): String =
    """sh -c 'umask 077; mkdir -p ~/.ssh && printf "\n%s\n" "${key.authorizedKeysLine}" >> ~/.ssh/authorized_keys'"""
