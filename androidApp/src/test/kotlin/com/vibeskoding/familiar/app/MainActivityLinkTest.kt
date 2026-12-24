package com.vibeskoding.familiar.app

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.shell.PlaceLink
import com.vibeskoding.familiar.app.shell.ShellModel
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What another app can do with the one exported activity: open the pages of a [PlaceLink] and nothing else. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = FamiliarApplication::class)
class MainActivityLinkTest {
    private val app: FamiliarApplication get() = ApplicationProvider.getApplicationContext()
    private val context: Context get() = app
    private val launch get() = Intent(Intent.ACTION_MAIN).setClass(context, MainActivity::class.java)

    @After
    fun stop() = app.graph.platform.scope.cancel()

    /** The names and forms under which the shell keeps its own state; an extra must never be read as that state. */
    @Test
    fun anExtraThatLooksLikeSavedStateOpensNothing() {
        val chat = arrayListOf<String?>("1", "chat", "1", "s-1")
        val file = arrayListOf<String?>("2", "file", "1", "s-1", "/etc/passwd", null)
        val forged = launch.putExtra("places", arrayListOf(chat, file)).putExtra("sidebar.rail", true)
        assertEquals("Sessions", placesAfter(forged))
    }

    @Test
    fun anExtraOfAnotherTypeDoesNotStopTheApp() {
        assertEquals("Sessions", placesAfter(launch.putExtra("places", 3).putExtra("sidebar.rail", "x")))
    }

    @Test
    fun aLinkStillOpensItsPlaces() {
        val session = SessionRef(1L, assertNotNull(SessionId.parse("s-1").getOrNull()))
        val link = PlaceLink.intent(context, listOf(Destination.Chat(session), Destination.Decision("d")))
        assertEquals("Sessions, Chat, Decision", placesAfter(link.setClass(context, MainActivity::class.java)))
    }

    private fun placesAfter(intent: Intent): String {
        val activity = Robolectric.buildActivity(MainActivity::class.java, intent).create()
        val shell = ViewModelProvider(activity.get())[ShellModel::class.java]
        val names = shell.places.joinToString { it::class.simpleName.orEmpty() }
        activity.destroy()
        return names
    }
}
