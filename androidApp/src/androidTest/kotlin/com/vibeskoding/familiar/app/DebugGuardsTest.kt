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
 * and the clean variants are not. If a guard stops working, the seeded cases turn red.
 */
@RunWith(AndroidJUnit4::class)
class DebugGuardsTest {
    private val seen = ConcurrentLinkedQueue<Throwable>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    /** StrictMode thread policies are per thread, so the recorder is installed on the main thread. */
    private fun record() = instrumentation.runOnMainSync { DebugGuards.install(GuardReaction.Record { seen.add(it) }) }

    @After
    fun restoreCrashOnViolation() = instrumentation.runOnMainSync { DebugGuards.install(GuardReaction.Crash) }

    // reason: a leaked closable is reported only when the garbage collector finalizes it, so the test must force that.
    @Suppress("ExplicitGarbageCollectionCall")
    private fun forceFinalization() {
        Runtime.getRuntime().gc()
        Runtime.getRuntime().runFinalization()
    }

    private fun readOnMainThread(file: File) {
        val done = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post {
            check(file.readText().isNotEmpty())
            done.countDown()
        }
        assertTrue("the main thread did not finish", done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
    }

    private fun readOnBackgroundThread(file: File) {
        val worker = Thread { check(file.readText().isNotEmpty()) }
        worker.start()
        worker.join(TimeUnit.SECONDS.toMillis(TIMEOUT_SECONDS))
    }

    @Test
    fun aSeededMainThreadReadIsReported() {
        val file = File(context.filesDir, "seeded-main-thread-read.txt").apply { writeText("seed") }
        record()
        readOnMainThread(file)
        file.delete()
        assertFalse("the seeded main-thread read went unnoticed", seen.isEmpty())
    }

    @Test
    fun aBackgroundReadIsNotReported() {
        val file = File(context.filesDir, "clean-background-read.txt").apply { writeText("clean") }
        record()
        readOnBackgroundThread(file)
        file.delete()
        assertTrue("StrictMode reported: $seen", seen.isEmpty())
    }

    @Test
    fun aSeededLeakedClosableIsReported() {
        val file = File(context.cacheDir, "seeded-leak.txt").apply { writeText("seed") }
        record()
        FileInputStream(file)
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS)
        while (seen.isEmpty() && System.nanoTime() < deadline) {
            forceFinalization()
        }
        file.delete()
        assertFalse("the seeded leaked closable went unnoticed", seen.isEmpty())
    }

    @Test
    fun aClosedStreamIsNotReported() {
        val file = File(context.cacheDir, "clean-closed.txt").apply { writeText("clean") }
        record()
        FileInputStream(file).use { it.read() }
        forceFinalization()
        file.delete()
        assertTrue("StrictMode reported: $seen", seen.isEmpty())
    }

    private companion object {
        const val TIMEOUT_SECONDS = 10L
    }
}
