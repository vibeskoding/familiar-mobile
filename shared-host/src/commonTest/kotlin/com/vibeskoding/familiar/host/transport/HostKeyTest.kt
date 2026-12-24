package com.vibeskoding.familiar.host.transport

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class HostKeyTest {
    private val bytes = byteArrayOf(1, 2, 3)
    private val key = HostKey("ssh-ed25519", bytes)

    @Test
    fun onlyTheSameTypeAndBytesAreEqual() {
        assertEquals(key, HostKey("ssh-ed25519", byteArrayOf(1, 2, 3)))
        assertEquals(key.hashCode(), HostKey("ssh-ed25519", byteArrayOf(1, 2, 3)).hashCode())
        assertNotEquals(key, HostKey("ssh-ed25519", byteArrayOf(1, 2, 4)))
        assertNotEquals(key, HostKey("ssh-ed25519", byteArrayOf(1, 2)))
        assertNotEquals(key, HostKey("ssh-rsa", byteArrayOf(1, 2, 3)))
    }

    @Test
    fun aCallerCannotChangeAKey() {
        bytes[0] = 9
        key.blob[1] = 9
        assertEquals(HostKey("ssh-ed25519", byteArrayOf(1, 2, 3)), key)
    }
}
