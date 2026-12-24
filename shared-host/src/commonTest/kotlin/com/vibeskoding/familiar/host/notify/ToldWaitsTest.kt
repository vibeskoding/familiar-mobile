package com.vibeskoding.familiar.host.notify

import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.notify.ToldWait
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ToldWaitsTest {
    private val store = InMemoryPhoneState()
    private val waits = ToldWaits(store)
    private val a = ref("a")
    private val b = ref("b")

    private fun ref(id: String) = SessionRef(1, checkNotNull(SessionId.parse(id.repeat(8)).getOrNull()))

    @Test
    fun whatWasToldIsReadBack() = runTest {
        assertEquals(emptyMap(), waits.load())
        val first = mapOf(a to ToldWait("r+1", isOpen = true), b to ToldWait(null, isOpen = true))
        waits.save(emptyMap(), first)
        assertEquals(first, ToldWaits(store).load())
        val second = mapOf(a to ToldWait("r+1", isOpen = false))
        waits.save(first, second)
        assertEquals(second, waits.load())
    }

    @Test
    fun anEntryThatCannotBeReadIsNoMemory() = runTest {
        val broken = mapOf("x/aaaaaaaa" to "+", "1/" to "+", "1" to "+", "1/bbbbbbbb" to "r1", "1/aaaaaaaa" to "")
        store.write("computers.waits", broken)
        assertEquals(emptyMap(), waits.load())
    }
}
