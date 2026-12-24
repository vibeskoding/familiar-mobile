package com.vibeskoding.familiar.app.adapter.update

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.presentation.update.sampleOffer
import com.vibeskoding.familiar.core.update.UpdateState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class UpdateNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notification = UpdateNotification(context)

    private fun shown() = manager.activeNotifications.map { shadowOf(it.notification).contentText.toString() }

    @Test
    fun onlyAVerifiedUpdateThatWaitsIsTold() {
        listOf(UpdateState.Idle, UpdateState.Available(sampleOffer), UpdateState.Installing(sampleOffer))
            .forEach(notification::tellAbout)
        assertEquals(emptyList(), shown())
        notification.tellAbout(UpdateState.Ready(sampleOffer))
        notification.tellAbout(UpdateState.Ready(sampleOffer))
        assertEquals(listOf("Familiar 1.1 waits for your tap to install."), shown())
        notification.putAway()
        assertEquals(emptyList(), shown())
    }

    @Test
    fun nothingIsPostedWhenThePersonTurnedNotificationsOff() {
        shadowOf(manager).setNotificationsEnabled(false)
        notification.tellAbout(UpdateState.Ready(sampleOffer))
        assertEquals(emptyList(), shown())
    }
}
