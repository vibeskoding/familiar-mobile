package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BackgroundChoiceTest {
    @Test
    fun theChoiceOfEachComputerIsKeptUntilItIsTakenBack() = runTest {
        val phone = InMemoryPhoneState()
        val choice = BackgroundChoice(phone)
        choice.accept(1)
        choice.accept(2)
        choice.reconsider(1)
        phone.write("background-off", mapOf("later" to "accepted"))
        assertEquals<Set<Long>>(setOf(2), BackgroundChoice(phone).accepted().first())
    }
}
