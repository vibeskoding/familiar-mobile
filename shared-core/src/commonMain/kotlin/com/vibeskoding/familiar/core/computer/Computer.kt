package com.vibeskoding.familiar.core.computer

/** Where an SSH server listens and who signs in. */
public data class SshAddress(val host: String, val port: Int, val username: String)

/** A computer the user added. [id] is the phone's own number for it; [label] is unique on this phone. */
public data class Computer(val id: Long, val label: String, val address: SshAddress)
