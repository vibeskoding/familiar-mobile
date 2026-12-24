package com.vibeskoding.familiar.core.signing

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SshWireTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun writesTheLengthBeforeAString() {
        assertContentEquals(bytes(0, 0, 0, 2, 0xC3, 0xA9), SshWire().string("é").bytes())
        assertContentEquals(bytes(0, 0, 0, 0), SshWire().string("").bytes())
        assertContentEquals(bytes(0x01, 0x02, 0x03, 0x04), SshWire().number(0x01020304).bytes())
    }

    @Test
    fun writesPositiveNumbersWithoutSpareZeros() {
        assertContentEquals(bytes(0, 0, 0, 1, 0x7F), SshWire().positiveNumber(bytes(0, 0, 0x7F)).bytes())
        assertContentEquals(bytes(0, 0, 0, 2, 0, 0x80), SshWire().positiveNumber(bytes(0x80)).bytes())
        assertContentEquals(bytes(0, 0, 0, 0), SshWire().positiveNumber(bytes(0, 0)).bytes())
    }

    @Test
    fun readsOnlyAWellFormedDerSignature() {
        val read = assertNotNull(EcdsaSignature.fromDer(bytes(0x30, 6, 2, 1, 5, 2, 1, 9)))
        assertContentEquals(bytes(5), read.r)
        assertContentEquals(bytes(9), read.s)
        val broken = listOf(
            bytes(),
            bytes(0x30),
            bytes(0x31, 6, 2, 1, 5, 2, 1, 9),
            bytes(0x30, 5, 2, 1, 5, 2, 1, 9),
            bytes(0x30, 6, 3, 1, 5, 2, 1, 9),
            bytes(0x30, 6, 2, 1, 5, 2, 2, 9),
            bytes(0x30, 7, 2, 1, 5, 2, 1, 9, 0),
            bytes(0x30, 4, 2, 0, 2, 0),
            bytes(0x30, 6, 2, -1, 5, 2, 1, 9),
        )
        broken.forEach { assertNull(EcdsaSignature.fromDer(it), it.joinToString()) }
    }

    @Test
    fun padsCoordinatesAndRefusesLongerOnes() {
        val key = assertNotNull(P256PublicKey.of(bytes(1), bytes(0, 2)))
        assertEquals(KEY_WIRE_BYTES, key.wire().size)
        assertNull(P256PublicKey.of(ByteArray(33) { 1 }, bytes(1)))
        assertNotNull(P256PublicKey.of(ByteArray(33).also { it[1] = 1 }, bytes(1)))
    }

    private companion object {
        /** Three lengths, the type, the curve and the 65 bytes of the point. */
        const val KEY_WIRE_BYTES = 3 * 4 + 19 + 8 + 65
    }
}
