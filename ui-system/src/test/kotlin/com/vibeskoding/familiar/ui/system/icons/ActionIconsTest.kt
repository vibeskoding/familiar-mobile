package com.vibeskoding.familiar.ui.system.icons

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ActionIconsTest {
    @Test
    fun theMapAnswersForEveryAction() {
        assertEquals(UiAction.entries.size, UiAction.entries.map(ActionIcons::of).size)
    }

    @Test
    fun theSameActionAlwaysGivesTheSameIcon() {
        assertEquals(ActionIcons.of(UiAction.Delete), ActionIcons.of(UiAction.Delete))
        assertEquals(ActionIcons.of(UiAction.Rename), ActionIcons.of(UiAction.Edit))
    }

    @Test
    fun opposedActionsAreDistinguishable() {
        assertNotEquals(ActionIcons.of(UiAction.Archive), ActionIcons.of(UiAction.Unarchive))
        assertNotEquals(ActionIcons.of(UiAction.Allow), ActionIcons.of(UiAction.Deny))
        assertNotEquals(ActionIcons.of(UiAction.Connect), ActionIcons.of(UiAction.Disconnect))
    }

    @Test
    fun noActionUsesASparkOrStarIcon() {
        val forbidden = listOf("AutoAwesome", "Star", "Spark", "Flare")
        for (icon in FamiliarIcon.entries) {
            assertTrue(forbidden.none { icon.name.contains(it) }, "${icon.name} is a spark or star shape")
        }
    }
}
