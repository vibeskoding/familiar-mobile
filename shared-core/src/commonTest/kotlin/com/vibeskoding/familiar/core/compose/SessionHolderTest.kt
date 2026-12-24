package com.vibeskoding.familiar.core.compose

import com.vibeskoding.familiar.core.session.SessionRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SessionHolderTest {
    private val background = SessionRow(kind = SessionRow.KIND_BACKGROUND, pid = 7)

    @Test
    fun aChatPanelHoldsTheSession() {
        assertEquals(SessionHolder.Editor, holderOf(background.copy(inPanel = true)))
        assertEquals(SessionHolder.Editor, holderOf(SessionRow(kind = "interactive", pid = 7, inOtherWindow = true)))
    }

    @Test
    fun aLiveSessionOutsideTheBackgroundIsHeldByItsProgram() {
        assertEquals(SessionHolder.OtherProgram, holderOf(SessionRow(kind = "interactive", pid = 7)))
        assertEquals(SessionHolder.OtherProgram, holderOf(SessionRow(pid = 7)))
    }

    @Test
    fun whatOnlyRunsInTheBackgroundOrNotAtAllIsFree() {
        assertNull(holderOf(background))
        assertNull(holderOf(background.copy(pid = null)))
        assertNull(holderOf(SessionRow(kind = "interactive")))
        assertNull(holderOf(SessionRow(kind = "interactive", pid = 0)))
        assertNull(holderOf(SessionRow()))
    }
}
