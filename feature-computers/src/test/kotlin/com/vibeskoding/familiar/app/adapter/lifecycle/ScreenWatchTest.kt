package com.vibeskoding.familiar.app.adapter.lifecycle

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityManager.RunningAppProcessInfo
import android.content.Context
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

/** US-057: the background rule starts with this signal. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class ScreenWatchTest {
    private val scope = CoroutineScope(UnconfinedTestDispatcher())
    private var visible: Boolean? = null

    private fun watch(importance: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val process = RunningAppProcessInfo().also {
            it.pid = Process.myPid()
            it.importance = importance
        }
        shadowOf(context.getSystemService(ActivityManager::class.java)).setProcesses(listOf(process))
        val watch = ScreenWatch { context }
        scope.launch { watch.onScreen().collect { visible = it } }
    }

    @After
    fun stop() = scope.cancel()

    @Test
    fun aScreenThatOpensAndClosesIsSeen() {
        watch(RunningAppProcessInfo.IMPORTANCE_CACHED)
        assertEquals(false, visible)
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        assertEquals(true, visible)
        activity.pause()
        assertEquals(true, visible)
        activity.stop()
        assertEquals(false, visible)
    }

    @Test
    fun aScreenThatWasOpenBeforeTheWatchCounts() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup()
        watch(RunningAppProcessInfo.IMPORTANCE_FOREGROUND)
        assertEquals(true, visible)
        activity.pause().stop()
        assertEquals(false, visible)
    }

    @Test
    fun aServiceAloneIsNoScreen() {
        watch(RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE)
        assertEquals(false, visible)
    }

    @Test
    fun aScreenBehindAnotherOneOfTheAppChangesNothing() {
        watch(RunningAppProcessInfo.IMPORTANCE_CACHED)
        val below = Robolectric.buildActivity(Activity::class.java).setup()
        Robolectric.buildActivity(Activity::class.java).setup()
        below.pause().stop()
        assertEquals(true, visible)
    }
}
