package com.vibeskoding.familiar.app.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.connection.ConnectionState
import com.vibeskoding.familiar.host.fake.FakeConnections
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class AfterUpdateReceiverTest {
    @Test
    fun onlyAndroidCanStartItAfterAReplacement() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val replaced = Intent(Intent.ACTION_MY_PACKAGE_REPLACED).setPackage(context.packageName)
        val receiver = context.packageManager
            .queryBroadcastReceivers(replaced, PackageManager.ResolveInfoFlags.of(0))
            .single { it.activityInfo.name == AfterUpdateReceiver::class.java.name }
        assertFalse(receiver.activityInfo.exported)
    }

    @Test
    fun itIsDoneWhenAComputerIsReached() = runTest {
        val connections = FakeConnections()
        val reached = async { untilReached(connections) }
        runCurrent()
        connections.current.value = mapOf(1L to ConnectionState.Connecting)
        runCurrent()
        assertFalse(reached.isCompleted)
        connections.current.value = mapOf(1L to ConnectionState.Connecting, 2L to ConnectionState.Online(5))
        assertTrue(reached.await())
    }

    @Test
    fun itGivesUpBeforeAndroidDoes() = runTest {
        val reached = async { untilReached(FakeConnections()) }
        advanceTimeBy(8_999)
        assertFalse(reached.isCompleted)
        assertFalse(reached.await())
        assertEquals(9_000, currentTime)
    }
}
