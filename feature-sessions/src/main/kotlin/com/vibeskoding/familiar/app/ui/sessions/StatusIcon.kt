package com.vibeskoding.familiar.app.ui.sessions

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.sessions.R
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.StateColours
import com.vibeskoding.familiar.core.session.SessionIcon
import com.vibeskoding.familiar.core.session.SessionPlace
import com.vibeskoding.familiar.core.session.SessionStatus
import com.vibeskoding.familiar.ui.system.component.StatusMark
import com.vibeskoding.familiar.ui.system.component.StatusShape
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The matrix is drawn in a box of 16 units, with the sizes of the reviewed prototype. */
private const val BOX = 16f
private const val RADIUS = 5.5f
private const val RING = 1.5f

/** Angles are degrees clockwise from 3 o'clock; the diagonal runs from the upper left to the lower right. */
private const val LOWER_RIGHT = 45f
private const val HALF_TURN = 180f
private const val FULL_TURN = 360f

/** Half the angle that a gap of 1.6 units takes on the ring and on the edge of the disc. */
private const val RING_GAP = 9.7f
private const val DISC_GAP = 8.4f

/** An arc by its start and its length, in degrees. */
private data class Arc(val start: Float, val sweep: Float)

private val WHOLE_RING = listOf(Arc(0f, FULL_TURN))

/** Breaks on the diagonal, and for the half-filled ring moved into the part that is not filled. */
private val RING_WITH_BREAKS = brokenRing(40f, 220f)
private val HALF_RING_WITH_BREAKS = brokenRing(235f, 388f)

private fun brokenRing(first: Float, second: Float): List<Arc> = listOf(
    Arc(first + RING_GAP, second - first - 2 * RING_GAP),
    Arc(second + RING_GAP, FULL_TURN + first - second - 2 * RING_GAP),
)

/** The one icon of a session (US-195): its colour is the status, its shape the place and the fork. */
@Composable
internal fun StatusIcon(icon: SessionIcon, word: String, modifier: Modifier = Modifier) {
    val place = stringResource(placeText(icon.place))
    val name = if (icon.forked) "$word, $place, ${stringResource(R.string.sessions_forked)}" else "$word, $place"
    val colour = colourOf(icon.status, FamiliarTheme.palette.state)
    val named = modifier.semantics { contentDescription = name }
    if (icon.status == SessionStatus.Working) {
        StatusMark(StatusShape.TurningArc, colour, named)
    } else {
        Box(named.size(IconTokens.row.toComposeDp()).drawBehind { drawPlace(icon, colour.toColor()) })
    }
}

private fun DrawScope.drawPlace(icon: SessionIcon, colour: Color) {
    when (icon.place) {
        SessionPlace.Project -> if (icon.forked) drawSplitDisc(colour) else drawCircle(colour, RADIUS * unit)

        SessionPlace.Inside -> {
            drawSegment(colour, Arc(LOWER_RIGHT, HALF_TURN))
            drawRing(colour, if (icon.forked) HALF_RING_WITH_BREAKS else WHOLE_RING)
        }

        SessionPlace.Outside -> drawRing(colour, if (icon.forked) RING_WITH_BREAKS else WHOLE_RING)
    }
}

private val DrawScope.unit: Float get() = size.minDimension / BOX

private fun DrawScope.pathOf(arc: Arc, radius: Float): Path =
    Path().apply { addArc(Rect(center, radius * unit), arc.start, arc.sweep) }

/** The two halves of the disc on each side of a diagonal gap. */
private fun DrawScope.drawSplitDisc(colour: Color) {
    drawSegment(colour, Arc(LOWER_RIGHT + DISC_GAP, HALF_TURN - 2 * DISC_GAP))
    drawSegment(colour, Arc(LOWER_RIGHT + HALF_TURN + DISC_GAP, HALF_TURN - 2 * DISC_GAP))
}

/** The part of the disc between [arc] and its chord. */
private fun DrawScope.drawSegment(colour: Color, arc: Arc) = drawPath(pathOf(arc, RADIUS), colour)

private fun DrawScope.drawRing(colour: Color, arcs: List<Arc>) {
    arcs.forEach { drawPath(pathOf(it, RADIUS - RING / 2), colour, style = Stroke(RING * unit)) }
}

@StringRes
private fun placeText(place: SessionPlace): Int = when (place) {
    SessionPlace.Project -> R.string.sessions_place_project
    SessionPlace.Inside -> R.string.sessions_place_inside
    SessionPlace.Outside -> R.string.sessions_place_outside
}

private fun colourOf(status: SessionStatus, colours: StateColours): Argb = when (status) {
    SessionStatus.Idle -> colours.saved
    SessionStatus.Working -> colours.working
    SessionStatus.NeedsYou -> colours.waiting
    SessionStatus.Done -> colours.done
    SessionStatus.Stopped -> colours.stopped
    SessionStatus.Archived -> colours.rewound
}
