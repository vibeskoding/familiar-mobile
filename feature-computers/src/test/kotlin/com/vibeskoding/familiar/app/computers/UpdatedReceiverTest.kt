package com.vibeskoding.familiar.app.computers

import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** TE-78: the receiver is declared for the one event of an update and hears nothing else. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = AlertApplication::class)
class UpdatedReceiverTest {
    private val app = ApplicationProvider.getApplicationContext<AlertApplication>()

    @Test
    fun itIsPrivateAndListensForTheUpdateOfThisApp() {
        val heard = app.packageManager.queryBroadcastReceivers(
            Intent(Intent.ACTION_MY_PACKAGE_REPLACED).setPackage(app.packageName),
            PackageManager.ResolveInfoFlags.of(0),
        ).map { it.activityInfo }
        val own = heard.single { it.name == UpdatedReceiver::class.java.name }
        assertFalse(own.exported)
    }

    @Test
    fun anotherEventAsksForNothing() {
        UpdatedReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(false, UpdatedReceiver.resumeAsked.value)
    }
}
