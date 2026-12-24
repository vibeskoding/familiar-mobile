package com.vibeskoding.familiar.core.driver

import com.vibeskoding.familiar.core.driver.SessionMode.AskFirst
import com.vibeskoding.familiar.core.driver.SessionMode.Auto
import com.vibeskoding.familiar.core.driver.SessionMode.Bypass
import com.vibeskoding.familiar.core.driver.SessionMode.EditFreely
import com.vibeskoding.familiar.core.driver.SessionMode.PlanOnly
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ModeCycleTest {
    private val cycle = ModeCycle(listOf(AskFirst, EditFreely, PlanOnly, Bypass, Auto))
    private val all = SessionMode.entries.toSet()
    private val withoutBypass = all - Bypass

    @Test
    fun everySwitchToAutoFromAStricterModePassesBypass() {
        listOf(AskFirst, EditFreely, PlanOnly).forEach {
            assertEquals(Bypass, loosestModeOnTheWay(it, Auto, cycle, all), it.key)
        }
    }

    @Test
    fun theLoosestModeIsNamedAndNotTheFirstLooserOne() {
        val mildFirst = ModeCycle(listOf(AskFirst, EditFreely, Auto, Bypass, PlanOnly))
        assertEquals(Bypass, loosestModeOnTheWay(AskFirst, PlanOnly, mildFirst, all))
    }

    @Test
    fun aSwitchThatPassesNothingLooserNamesNothing() {
        listOf(
            AskFirst to EditFreely,
            Auto to AskFirst,
            Auto to EditFreely,
            Auto to PlanOnly,
            PlanOnly to Bypass,
            Bypass to AskFirst,
        ).forEach { (from, to) -> assertNull(loosestModeOnTheWay(from, to, cycle, all), "$from to $to") }
        assertEquals(EditFreely, loosestModeOnTheWay(AskFirst, PlanOnly, cycle, all))
    }

    @Test
    fun aSessionWithoutBypassDoesNotPassIt() {
        assertNull(loosestModeOnTheWay(PlanOnly, Auto, cycle, withoutBypass))
        assertNull(loosestModeOnTheWay(AskFirst, Auto, cycle, withoutBypass))
        assertEquals(Auto, loosestModeOnTheWay(PlanOnly, AskFirst, cycle, withoutBypass))
    }

    @Test
    fun unknownModesCountAsOffered() {
        SessionMode.entries.forEach { from ->
            SessionMode.entries.forEach { to ->
                assertEquals(loosestModeOnTheWay(from, to, cycle, all), loosestModeOnTheWay(from, to, cycle, null))
            }
        }
    }

    @Test
    fun anUnknownOrderCountsEveryOfferedModeAsPassed() {
        assertEquals(Bypass, loosestModeOnTheWay(AskFirst, EditFreely, null, null))
        assertEquals(Bypass, loosestModeOnTheWay(Auto, AskFirst, null, all))
        assertEquals(Auto, loosestModeOnTheWay(AskFirst, EditFreely, null, withoutBypass))
        assertNull(loosestModeOnTheWay(Bypass, AskFirst, null, null))
    }

    @Test
    fun aTargetTheSessionLacksPassesAFullTurn() {
        val offered = setOf(AskFirst, EditFreely, Auto)
        assertEquals(Auto, loosestModeOnTheWay(EditFreely, PlanOnly, cycle, offered))
    }

    @Test
    fun noSwitchPassesNothing() {
        SessionMode.entries.forEach { assertNull(loosestModeOnTheWay(it, it, null, null)) }
    }

    @Test
    fun aCycleThatMissesOrRepeatsAModeIsRefused() {
        assertFailsWith<IllegalArgumentException> { ModeCycle(listOf(AskFirst, PlanOnly)) }
        assertFailsWith<IllegalArgumentException> { ModeCycle(listOf(AskFirst, AskFirst, PlanOnly, Bypass, Auto)) }
    }
}
