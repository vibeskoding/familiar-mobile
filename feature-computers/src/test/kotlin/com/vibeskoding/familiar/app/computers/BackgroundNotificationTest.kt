package com.vibeskoding.familiar.app.computers

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.adapter.background.AndroidKeepAlive
import com.vibeskoding.familiar.app.adapter.background.BACKGROUND_NOTICE_ID
import com.vibeskoding.familiar.app.adapter.background.KeepAliveForegroundService
import com.vibeskoding.familiar.app.adapter.background.NoticeButton
import com.vibeskoding.familiar.host.connection.ActiveSessions
import com.vibeskoding.familiar.host.connection.BackgroundNotice
import kotlinx.coroutines.CompletableDeferred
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
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** US-057.1: what Android is asked for and what the person reads. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val shadow = shadowOf(context as Application)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val scope = CoroutineScope(UnconfinedTestDispatcher())
    private val keepAlive = AndroidKeepAlive(::backgroundNotification) { context }
    private var service: ServiceController<KeepAliveForegroundService>? = null

    private fun notice(working: Int = 1, waiting: Int = 0) =
        BackgroundNotice(listOf("Desk"), emptyList(), ActiveSessions(working, waiting))

    /** Does what Android does with the start the adapter asked for. */
    private fun comeUp(intent: Intent): KeepAliveForegroundService =
        Robolectric.buildService(KeepAliveForegroundService::class.java, intent)
            .also { service = it }
            .create()
            .startCommand(0, 1)
            .get()

    private fun textOf(notification: Notification?): String? =
        notification?.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()

    @After
    fun stop() {
        scope.cancel()
        if (KeepAliveForegroundService.running.value) service?.destroy()
    }

    @Test
    fun theServiceShowsTheNoticeItWasStartedWith() {
        assertTrue(keepAlive.start(notice(working = 1, waiting = 1)))
        val up = comeUp(assertNotNull(shadow.nextStartedService))
        assertTrue(KeepAliveForegroundService.running.value)
        val shown = shadowOf(up).lastForegroundNotification
        assertEquals("Connected to Desk · 1 working · 1 needs you", textOf(shown))
        assertEquals(listOf("Disconnect", "Lock now"), shown.actions.map { it.title.toString() })
        assertEquals(Notification.VISIBILITY_SECRET, shown.visibility)
        val channel = notifications.getNotificationChannel(shown.channelId)
        assertEquals(NotificationManager.IMPORTANCE_MIN, channel.importance)
        service?.destroy()
        assertFalse(KeepAliveForegroundService.running.value)
    }

    @Test
    fun aChangeReplacesTheTextOfTheSameNotification() {
        keepAlive.start(notice())
        keepAlive.update(notice(working = 2))
        val shown = shadowOf(notifications).getNotification(BACKGROUND_NOTICE_ID)
        assertEquals("Connected to Desk · 2 working", textOf(shown))
        assertEquals(1, shadowOf(notifications).size())
    }

    @Test
    fun aStartWithoutANoticeEndsAgain() {
        val up = comeUp(KeepAliveForegroundService.intent(context))
        assertTrue(shadowOf(up).isStoppedBySelf)
        assertFalse(KeepAliveForegroundService.running.value)
    }

    @Test
    fun stoppingEndsTheService() {
        keepAlive.stop()
        val stopped = assertNotNull(shadow.nextStoppedService)
        assertEquals(KeepAliveForegroundService::class.java.name, stopped.component?.className)
    }

    /** Presses the button [label] of the notification the service shows. */
    private fun press(up: KeepAliveForegroundService, label: String) {
        val actions = shadowOf(up).lastForegroundNotification.actions
        actions.single { it.title.toString() == label }.actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun buttonsAreHeardOnlyWhileTheServiceIsUp() {
        val pressed = mutableListOf<NoticeButton>()
        val before = shadow.registeredReceivers.size
        scope.launch { keepAlive.answerButtons { pressed += it } }
        assertEquals(before, shadow.registeredReceivers.size)

        keepAlive.start(notice())
        val up = comeUp(assertNotNull(shadow.nextStartedService))
        press(up, "Disconnect")
        press(up, "Lock now")
        assertEquals(listOf(NoticeButton.Disconnect, NoticeButton.LockNow), pressed)

        service?.destroy()
        assertEquals(before, shadow.registeredReceivers.size)
    }

    @Test
    fun anAnswerIsFinishedAlsoWhenTheServiceEndsMeanwhile() {
        val stored = CompletableDeferred<Unit>()
        var locked = false
        scope.launch {
            keepAlive.answerButtons {
                stored.await()
                locked = true
            }
        }
        keepAlive.start(notice())
        press(comeUp(assertNotNull(shadow.nextStartedService)), "Lock now")
        service?.destroy()
        assertFalse(locked)
        stored.complete(Unit)
        assertTrue(locked)
    }

    @Test
    fun theManifestDeclaresAPrivateServiceOfTheSpecialType() {
        val flags = PackageManager.ComponentInfoFlags.of(0)
        val name = assertNotNull(KeepAliveForegroundService.intent(context).component)
        val info = context.packageManager.getServiceInfo(name, flags)
        assertFalse(info.exported)
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, info.foregroundServiceType)
    }

    @Test
    fun theLineSaysOnlyWhatIsTrue() {
        fun line(connected: Int, connecting: Int, working: Int = 0, waiting: Int = 0): String {
            fun labels(count: Int) = List(count) { "Desk $it" }
            val notice = BackgroundNotice(labels(connected), labels(connecting), ActiveSessions(working, waiting))
            return lineOf(context.resources, notice)
        }
        assertEquals("Connected to Desk 0", line(1, 0))
        assertEquals("Connecting to Desk 0 · 1 working", line(0, 1, working = 1))
        assertEquals("Connected to 2 computers · 3 working · 2 need you", line(2, 0, working = 3, waiting = 2))
        assertEquals("Connected to Desk 0 · Connecting to 2 computers", line(1, 2))
        assertEquals("Background connection", line(0, 0))
    }

    @Test
    @Config(sdk = [36], qualifiers = "in")
    fun theLineIsTranslated() {
        val notice = BackgroundNotice(listOf("Meja"), emptyList(), ActiveSessions(1, 1))
        assertEquals("Tersambung ke Meja · 1 bekerja · 1 menunggu Anda", lineOf(context.resources, notice))
    }
}
