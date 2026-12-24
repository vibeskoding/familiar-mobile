package com.vibeskoding.familiar.host.computer

import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class KeyReplacementsTest {
    private val store = InMemoryPhoneState()
    private val replacements = KeyReplacements(store)

    @Test
    fun eachComputerHasItsOwnNewestFirst() = runTest {
        replacements.record(1, KeyReplacement(10, "SHA256:a", "SHA256:b"))
        replacements.record(1, KeyReplacement(20, "SHA256:b", "SHA256:c/+"))
        replacements.record(11, KeyReplacement(30, "SHA256:x", "SHA256:y"))
        assertEquals(listOf(20L, 10L), replacements.of(1).first().map { it.atMillis })
        assertEquals(listOf(KeyReplacement(30, "SHA256:x", "SHA256:y")), replacements.of(11).first())
    }

    @Test
    fun forgettingOneComputerKeepsTheOthers() = runTest {
        replacements.record(1, KeyReplacement(10, "a", "b"))
        replacements.record(11, KeyReplacement(30, "x", "y"))
        replacements.forget(1)
        assertEquals(emptyList(), replacements.of(1).first())
        assertEquals(1, replacements.of(11).first().size)
    }

    @Test
    fun anEntryThatCannotBeReadIsLeftOut() = runTest {
        store.write("computers.keys", mapOf("1/soon" to "a b", "1/5" to "only-one", "1/6" to "a b c"))
        assertEquals(emptyList(), replacements.of(1).first())
    }
}
