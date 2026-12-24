package com.vibeskoding.familiar.app.adapter.background

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.connection.StopReason
import com.vibeskoding.familiar.host.connection.ProcessEnd
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivityManager.ApplicationExitInfoBuilder
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val STARTED = 1_000_000L

/** US-057.5: the reason is what Android says about the first end after the service came up. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class AndroidProcessEndsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val shadow = shadowOf(context.getSystemService(ActivityManager::class.java))

    /** The phone itself runs since [bootMillis]. */
    private fun ends(bootMillis: Long = 0) =
        AndroidProcessEnds({ bootMillis + SystemClock.elapsedRealtime() }, UnconfinedTestDispatcher()) { context }

    private fun ended(atMillis: Long, reason: Int, process: String = context.packageName) {
        val info = ApplicationExitInfoBuilder.newBuilder()
            .setTimestamp(atMillis)
            .setReason(reason)
            .setProcessName(process)
            .build()
        shadow.addApplicationExitInfo(info)
    }

    @Test
    fun theFirstEndAfterTheStartCounts() = runTest {
        ended(STARTED - 1, ApplicationExitInfo.REASON_CRASH)
        ended(STARTED + 10, ApplicationExitInfo.REASON_CRASH, process = "${context.packageName}:other")
        ended(STARTED + 20, ApplicationExitInfo.REASON_LOW_MEMORY)
        ended(STARTED + 30, ApplicationExitInfo.REASON_USER_REQUESTED)
        assertEquals(ProcessEnd(STARTED + 20, StopReason.System), ends().firstSince(STARTED))
    }

    @Test
    fun withoutAnEndARestartOfThePhoneIsTheReason() = runTest {
        assertEquals(ProcessEnd(STARTED + 5, StopReason.Restarted), ends(STARTED + 5).firstSince(STARTED))
        assertNull(ends(STARTED).firstSince(STARTED))
    }

    @Test
    fun theReasonsOfAndroidAreSortedForThePerson() {
        val expected = mapOf(
            ApplicationExitInfo.REASON_CRASH to StopReason.Fault,
            ApplicationExitInfo.REASON_ANR to StopReason.Fault,
            ApplicationExitInfo.REASON_USER_REQUESTED to StopReason.Closed,
            ApplicationExitInfo.REASON_PACKAGE_UPDATED to StopReason.Updated,
            ApplicationExitInfo.REASON_UNKNOWN to StopReason.Unknown,
            ApplicationExitInfo.REASON_SIGNALED to StopReason.System,
            ApplicationExitInfo.REASON_FREEZER to StopReason.System,
            Int.MAX_VALUE to StopReason.System,
        )
        assertEquals(expected, expected.mapValues { (reason, _) -> reasonOf(reason) })
    }
}
