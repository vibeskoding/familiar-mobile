package com.vibeskoding.familiar.app.shell

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.core.model.SessionId
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PlaceLinkTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val session = SessionRef(1L, assertNotNull(SessionId.parse("s-1").getOrNull()))
    private val card = listOf(Destination.Chat(session), Destination.Decision("ď 🚀"))
    private val firstPlace = "com.vibeskoding.familiar.extra.PLACE_0"
    private val secondPlace = "com.vibeskoding.familiar.extra.PLACE_1"

    @Test
    fun aLinkBringsItsPlacesInOrder() {
        assertEquals(card, PlaceLink.placesOf(PlaceLink.intent(context, card)))
        val one = listOf(Destination.ComputerCards(7))
        assertEquals(one, PlaceLink.placesOf(PlaceLink.intent(context, one)))
    }

    @Test
    fun linksToDifferentPlacesAreDifferentForTheSystem() {
        val first = PlaceLink.intent(context, card)
        val other = PlaceLink.intent(context, listOf(Destination.Chat(session), Destination.Decision("e")))
        assertFalse(first.filterEquals(other))
        assertEquals(true, first.filterEquals(PlaceLink.intent(context, card)))
    }

    @Test
    fun theLauncherAndTheListOfRecentAppsOpenNoPlace() {
        assertEquals(emptyList(), PlaceLink.placesOf(Intent(Intent.ACTION_MAIN)))
        val again = PlaceLink.intent(context, card).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        assertEquals(emptyList(), PlaceLink.placesOf(again))
        assertEquals(emptyList(), PlaceLink.placesOf(PlaceLink.intent(context, card).setAction(Intent.ACTION_VIEW)))
    }

    @Test
    fun aPlaceThatStartsSomethingOrNamesAPathIsNeverOpened() {
        val refused = listOf(
            Destination.Terminal(session),
            Destination.AgentTerminal(1),
            Destination.Files(session, "/etc"),
            Destination.FileView(session, "/etc/passwd"),
            Destination.FolderTerminal(1, "/etc"),
            Destination.Project(1, "/etc"),
            Destination.NewSession,
            Destination.Report(),
        )
        refused.forEach { place ->
            assertFailsWith<IllegalArgumentException> { PlaceLink.intent(context, listOf(place)) }
            val forged = PlaceLink.intent(context, card).putExtra(secondPlace, PlaceCodec.encode(place).toTypedArray())
            assertEquals(emptyList(), PlaceLink.placesOf(forged), "$place")
        }
        assertFailsWith<IllegalArgumentException> { PlaceLink.intent(context, emptyList()) }
    }

    @Test
    fun aBrokenLinkOpensNothing() {
        val broken = listOf(emptyList<String?>(), listOf(null), listOf("later"), listOf("chat", "x", "s"))
        broken.forEach { texts ->
            val link = PlaceLink.intent(context, card).putExtra(firstPlace, texts.toTypedArray())
            assertEquals(emptyList(), PlaceLink.placesOf(link), "$texts")
        }
        val wrongType = PlaceLink.intent(context, card).putExtra(firstPlace, 3)
        assertEquals(emptyList(), PlaceLink.placesOf(wrongType))
    }
}
