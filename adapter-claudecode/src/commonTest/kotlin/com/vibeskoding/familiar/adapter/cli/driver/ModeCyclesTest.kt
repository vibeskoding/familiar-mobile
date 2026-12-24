package com.vibeskoding.familiar.adapter.cli.driver

import com.vibeskoding.familiar.core.driver.SessionMode
import com.vibeskoding.familiar.core.driver.loosestModeOnTheWay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ModeCyclesTest {
    @Test
    fun theRecordedVersionHasBypassBeforeAuto() {
        val keys = requireNotNull(modeCycleOf("2.1.348")).order.map { it.key }
        assertEquals(listOf("default", "acceptEdits", "plan", "bypassPermissions", "auto"), keys)
    }

    @Test
    fun aVersionWithoutARecordedOrderHasNoneAndWarnsOfBypass() {
        listOf(null, "", "2.1.347", "2.1.357", "2.1.3480", "v2.1.348", "3.0.0").forEach { version ->
            assertNull(modeCycleOf(version), version)
            val warned = loosestModeOnTheWay(SessionMode.Auto, SessionMode.AskFirst, modeCycleOf(version), null)
            assertEquals(SessionMode.Bypass, warned, version)
        }
    }
}
