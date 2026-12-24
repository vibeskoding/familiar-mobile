package com.vibeskoding.familiar.app.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkManager
import com.vibeskoding.familiar.app.adapter.update.DailyCheck
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class DailyCheckTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** WorkManager reads its own store and must not do so on the main thread. */
    private val background = Executors.newSingleThreadExecutor()

    @Before
    fun startWorkManager() {
        WorkManager.initialize(
            context,
            Configuration.Builder().setExecutor(background).setTaskExecutor(background).build(),
        )
    }

    @After
    fun stopTheThread() {
        background.shutdown()
        assertTrue(background.awaitTermination(TIMEOUT_SECONDS, TimeUnit.SECONDS))
    }

    // reason: this get waits for a future; it looks nothing up
    @Suppress("ExplicitCollectionElementAccessMethod")
    private fun planned() = WorkManager.getInstance(context).getWorkInfosForUniqueWork(DailyCheck.NAME)
        .get(TIMEOUT_SECONDS, TimeUnit.SECONDS)

    @Test
    fun theCheckRunsOnceADayOnAnyNetworkAndIsPlannedOnce() {
        DailyCheck(context, UpdateCheckWorker::class.java).plan()
        val first = planned().single()
        assertEquals(TimeUnit.DAYS.toMillis(1), first.periodicityInfo?.repeatIntervalMillis)
        assertEquals(TimeUnit.HOURS.toMillis(4), first.periodicityInfo?.flexIntervalMillis)
        assertEquals(NetworkType.CONNECTED, first.constraints.requiredNetworkType)
        DailyCheck(context, UpdateCheckWorker::class.java).plan()
        assertEquals(first.id, planned().single().id)
    }

    private companion object {
        const val TIMEOUT_SECONDS = 10L
    }
}
