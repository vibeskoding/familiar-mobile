package com.vibeskoding.familiar.app.shell

import android.content.Context
import android.content.Intent
import com.vibeskoding.familiar.app.feature.Destination

/**
 * An intent that opens the app at a place, for a notification. The places lie one above the other: a session and then
 * its card makes Back go from the card to the session and then to the list (US-054.7).
 *
 * Any app may start the activity, so reading is defensive and a link only shows a page: a place that starts something
 * on the computer or names a path is never opened from outside.
 */
object PlaceLink {
    private const val ACTION = "com.vibeskoding.familiar.action.OPEN_PLACE"
    private const val PLACE = "com.vibeskoding.familiar.extra.PLACE_"

    /** The intent for [places]. Two links to different places never replace each other in a `PendingIntent`. */
    fun intent(context: Context, places: List<Destination>): Intent {
        require(places.isNotEmpty() && places.all(::mayOpen)) { "a link cannot open $places" }
        val texts = places.map(PlaceCodec::encode)
        val toTheOpenApp = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        return Intent(ACTION)
            .setComponent(context.packageManager.getLaunchIntentForPackage(context.packageName)?.component)
            .setPackage(context.packageName)
            .setIdentifier(texts.toString())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or toTheOpenApp)
            .apply { texts.forEachIndexed { index, place -> putExtra(PLACE + index, place.toTypedArray()) } }
    }

    /**
     * The places [intent] asks for; none when it is no link, when one place cannot be read or opened, or when the
     * person comes back through the list of recent apps, which delivers the old intent again.
     */
    fun placesOf(intent: Intent): List<Destination> {
        val isAgain = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (intent.action != ACTION || isAgain) return emptyList()
        val places = generateSequence(0) { it + 1 }
            .map { intent.getStringArrayExtra(PLACE + it) }
            .takeWhile { it != null }
            .map { texts -> PlaceCodec.decode(texts.orEmpty().toList())?.takeIf(::mayOpen) }
            .toList()
        return places.filterNotNull().takeIf { it.size == places.size }.orEmpty()
    }

    private fun mayOpen(place: Destination): Boolean = when (place) {
        is Destination.Chat, is Destination.Decision, is Destination.ComputerDetails, is Destination.ComputerCards,
        Destination.ApprovalHistory, Destination.Computers, Destination.Settings, Destination.About,
        -> true

        is Destination.Agents, is Destination.Terminal, is Destination.AgentTerminal, is Destination.Files,
        is Destination.FileView, is Destination.Changes, is Destination.Project, is Destination.FolderTerminal,
        is Destination.Report,
        Destination.Sessions, Destination.Search, Destination.NewSession, Destination.AddComputer,
        -> false
    }
}
