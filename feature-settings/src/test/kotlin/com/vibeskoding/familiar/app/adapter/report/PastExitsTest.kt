package com.vibeskoding.familiar.app.adapter.report

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ProblemReason
import com.vibeskoding.familiar.core.report.ProblemRecorder
import com.vibeskoding.familiar.core.report.ProblemState
import com.vibeskoding.familiar.core.report.ReportAction
import com.vibeskoding.familiar.host.fake.InMemoryPhoneState
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivityManager.ApplicationExitInfoBuilder
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PastExitsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val shadow = shadowOf(context.getSystemService(ActivityManager::class.java))
    private val recorded = mutableListOf<ProblemCode>()
    private val recorder = object : ProblemRecorder {
        override fun problem(code: ProblemCode, state: ProblemState?, error: ProblemReason?) {
            recorded += code
        }

        override fun action(action: ReportAction) = Unit
    }
    private val exits = PastExits(context, InMemoryPhoneState())

    private fun ended(reason: Int, at: Long) = shadow.addApplicationExitInfo(
        ApplicationExitInfoBuilder.newBuilder().setProcessName(context.packageName).setReason(reason).setTimestamp(at)
            .build(),
    )

    @Test
    fun aCrashIsRecordedOnce() = runTest {
        ended(ApplicationExitInfo.REASON_CRASH, at = 1_000)
        exits.recordNew(recorder)
        exits.recordNew(recorder)
        assertEquals(listOf(ProblemCode.AppClosed), recorded)
        ended(ApplicationExitInfo.REASON_ANR, at = 2_000)
        exits.recordNew(recorder)
        assertEquals(2, recorded.size)
    }

    @Test
    fun anEndThatThePersonOrAndroidChoseIsNoProblem() = runTest {
        exits.recordNew(recorder)
        ended(ApplicationExitInfo.REASON_USER_REQUESTED, at = 1_000)
        ended(ApplicationExitInfo.REASON_LOW_MEMORY, at = 2_000)
        ended(ApplicationExitInfo.REASON_EXIT_SELF, at = 3_000)
        exits.recordNew(recorder)
        assertEquals(emptyList(), recorded)
    }
}
