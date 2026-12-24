package com.vibeskoding.familiar.app

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import leakcanary.LeakAssertions
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves the leak guard of TE-120: an activity kept reachable after it finishes makes `assertNoLeaks` fail, and the
 * same flow without the leak passes. LeakCanary runs only in the debug variant.
 */
@RunWith(AndroidJUnit4::class)
class LeakDetectionTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    /** Our own launch path has to stay clean: here a violation ends the run. */
    @Before
    fun endTheRunOnAViolation() = instrumentation.runOnMainSync { DebugGuards.install(GuardReaction.Crash) }

    @After
    fun restoreTheGuardsOfTheApp() = instrumentation.runOnMainSync {
        (instrumentation.targetContext.applicationContext as FamiliarApplication).installGuards()
    }

    @Test
    fun aSeededActivityLeakFailsTheTest() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { leakedActivities.add(it) }
        }
        assertThrows(AssertionError::class.java) { LeakAssertions.assertNoLeaks() }
        leakedActivities.clear()
    }

    @Test
    fun aCleanActivityFlowPasses() {
        ActivityScenario.launch(MainActivity::class.java).use { }
        LeakAssertions.assertNoLeaks()
    }

    private companion object {
        /** Static on purpose: the seeded leak. */
        val leakedActivities = mutableListOf<MainActivity>()
    }
}
