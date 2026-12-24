package com.vibeskoding.familiar.host.notify

import com.vibeskoding.familiar.core.notify.NotifyConsent
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import com.vibeskoding.familiar.host.time.WallClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class NotifyConsentsTest {
    @Test
    fun bothChoicesAreKept() = runTest {
        val store = InMemoryPhoneState()
        val consents = NotifyConsents(store, WallClock { 42L })
        assertEquals(NotifyConsent(), consents.current.first())
        consents.explained()
        assertEquals(NotifyConsent(wasExplained = true), consents.current.first())
        consents.hide()
        val again = NotifyConsents(store, WallClock { 0L })
        assertEquals(NotifyConsent(wasExplained = true, hiddenAtMs = 42L), again.current.first())
    }
}
