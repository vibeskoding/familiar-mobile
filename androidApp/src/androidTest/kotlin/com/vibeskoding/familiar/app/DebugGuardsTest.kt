package com.vibeskoding.familiar.app

import android.os.Handler
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Proves the guards of TE-120 on a device: a seeded main-thread read and a seeded leaked closable are each reported,
 * and the clean variants are not. StrictMode reports after the violating message finishes, so every positive case waits
 * on a latch that the recorder counts down; none of them races the report.
 */
@RunWith(AndroidJUnit4::class)
class DebugGuardsTest {
    private val seen = ConcurrentLinkedQueue<Throwable>()
    private val reported = CountDownLatch(1)
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val application = context.applicationContext as FamiliarApplication

    /** StrictMode thread policies are per thread, so the recorder is installed on the main thread. */
    private fun record() = instrumentation.runOnMainSync {
        DebugGuards.install(
            GuardReaction.Record {
                seen.add(it)
                reported.countDown()
            },
        )
    }

    @After
    fun restoreTheGuardsOfTheApp() = instrumentation.runOnMainSync { application.installGuards() }

    private fun awaitReport(): Boolean = reported.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)

    /** Returns once every message that was queued on the main thread before this call has finished. */
    private fun awaitMainThreadIdle() {
        val idle = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post { idle.countDown() }
        assertTrue("the main thread did not become idle", idle.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
    }

    // reason: a leaked closable is reported only when the garbage collector finalizes it, so the test must force that.
    @Suppress("ExplicitGarbageCollectionCall")
    private fun forceFinalization() {
        Runtime.getRuntime().gc()
        Runtime.getRuntime().runFinalization()
    }

    @Test
    fun aSeededMainThreadReadIsReported() {
        val file = File(context.filesDir, "seeded-main-thread-read.txt").apply { writeText("seed") }
        record()
        Handler(Looper.getMainLooper()).post { check(file.readText().isNotEmpty()) }
        val reportedInTime = awaitReport()
        file.delete()
        assertTrue("the seeded main-thread read went unnoticed", reportedInTime)
    }

    /** The penalty of the platform ends the process, and this test with it. */
    @Test
    fun aViolationDoesNotEndTheApp() {
        val file = File(context.filesDir, "seeded-survivable-read.txt").apply { writeText("seed") }
        instrumentation.runOnMainSync { application.installGuards() }
        Handler(Looper.getMainLooper()).post { check(file.readText().isNotEmpty()) }
        awaitMainThreadIdle()
        file.delete()
    }

    @Test
    fun aBackgroundReadIsNotReported() {
        val file = File(context.filesDir, "clean-background-read.txt").apply { writeText("clean") }
        record()
        val worker = Thread { check(file.readText().isNotEmpty()) }
        worker.start()
        worker.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS))
        awaitMainThreadIdle()
        file.delete()
        assertTrue("StrictMode reported: $seen", seen.isEmpty())
    }

    @Test
    fun aSeededLeakedClosableIsReported() {
        val file = File(context.cacheDir, "seeded-leak.txt").apply { writeText("seed") }
        record()
        FileInputStream(file)
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS)
        while (!reported.await(POLL_MILLIS, TimeUnit.MILLISECONDS) && System.nanoTime() < deadline) {
            forceFinalization()
        }
        file.delete()
        assertFalse("the seeded leaked closable went unnoticed", seen.isEmpty())
    }

    @Test
    fun aClosedStreamIsNotReported() {
        val file = File(context.cacheDir, "clean-closed.txt").apply { writeText("clean") }
        record()
        FileInputStream(file).use { check(it.read() >= 0) }
        forceFinalization()
        awaitMainThreadIdle()
        file.delete()
        assertTrue("StrictMode reported: $seen", seen.isEmpty())
    }

    private companion object {
        const val TIMEOUT_SECONDS = 10L
        const val POLL_MILLIS = 100L
    }
}
