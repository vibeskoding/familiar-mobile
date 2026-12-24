package com.vibeskoding.familiar.app.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.vibeskoding.familiar.app.chat.R
import com.vibeskoding.familiar.app.presentation.chat.Working
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.format.formatElapsed
import com.vibeskoding.familiar.core.format.formatTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.rememberTurn
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

private val TICK = 1.seconds
private val VERB_TIME = 8.seconds
private const val DOTS = 3
private const val FULL_TURN = 360f
private const val HALF_TURN = 180f
private const val FAINTEST = 0.3f

/** The time [now] says, read once each second and only while this is shown. */
@Composable
internal fun rememberTime(now: () -> Long): State<Long> {
    val read by rememberUpdatedState(now)
    return produceState(now(), Unit) {
        while (true) {
            delay(TICK)
            value = read()
        }
    }
}

/**
 * Says that a turn runs, for how long and what it does; [now] is the time. While agents run it opens them with
 * [onAgents]. Its verb changes too often to be read aloud, so a screen reader hears "Working" and the facts.
 */
@Composable
internal fun WorkingLine(working: Working, now: () -> Long, onAgents: () -> Unit, modifier: Modifier = Modifier) {
    val time by rememberTime(now)
    val elapsed = working.startedAtMillis?.let { (time - it).coerceAtLeast(0L) }
    val facts = factsOf(working, elapsed)
    val name = (listOf(stringResource(R.string.chat_working)) + facts).joinToString(SEPARATOR)
    val verbs = stringArrayResource(R.array.chat_working_verbs)
    val verb = stringResource(R.string.chat_working_verb, verbs[verbIndex(working.startedAtMillis, time, verbs.size)])
    val hasAgents = working.agents > 0
    Row(
        modifier.fillMaxWidth().then(if (hasAgents) Modifier.opensAgents(name, onAgents) else Modifier.named(name)),
        Arrangement.spacedBy(SpacingTokens.s2.toComposeDp()),
        Alignment.CenterVertically,
    ) {
        WorkingDots()
        FamiliarText(
            text = (listOf(verb) + facts).joinToString(SEPARATOR),
            modifier = Modifier.weight(1f, fill = false),
            role = TextRole.Meta,
            colour = FamiliarTheme.palette.surface.foregroundMuted,
            maxLines = 1,
        )
        if (hasAgents) {
            FamiliarIconImage(
                FamiliarIcon.ChevronRight,
                label = null,
                colour = FamiliarTheme.palette.surface.foregroundMuted,
            )
        }
    }
}

@Composable
private fun Modifier.named(name: String): Modifier =
    padding(top = SpacingTokens.s1.toComposeDp()).clearAndSetSemantics { contentDescription = name }

@Composable
private fun Modifier.opensAgents(name: String, onAgents: () -> Unit): Modifier {
    val label = stringResource(R.string.chat_agents_open)
    return heightIn(ControlTokens.hitTouch.toComposeDp()).clickable(role = Role.Button, onClick = onAgents)
        .clearAndSetSemantics {
            contentDescription = name
            role = Role.Button
            onClick(label) {
                onAgents()
                true
            }
        }
}

@Composable
private fun factsOf(working: Working, elapsed: Long?): List<String> = listOfNotNull(
    elapsed?.let { formatElapsed(it) },
    working.doing?.let { stringResource(presentOf(it)) },
    if (working.tokens > 0L) stringResource(R.string.chat_working_tokens, formatTokens(working.tokens)) else null,
    if (working.agents > 0) {
        pluralStringResource(R.plurals.chat_working_agents, working.agents, working.agents)
    } else {
        null
    },
)

/** The same turn begins with the same verb and then takes the next of [count] every [VERB_TIME]. */
internal fun verbIndex(startedAtMillis: Long?, now: Long, count: Int): Int {
    val start = startedAtMillis ?: 0L
    val step = (now - start).coerceAtLeast(0L) / VERB_TIME.inWholeMilliseconds
    return (start.hashCode() + step).mod(count)
}

/** Three dots that light up one after the other; they stand still when the person turned animations off. */
@Composable
private fun WorkingDots() {
    val turn = rememberTurn()
    val colour = FamiliarTheme.palette.state.brand.toColor()
    val size = SpacingTokens.s1.toComposeDp()
    Row(horizontalArrangement = Arrangement.spacedBy(size)) {
        repeat(DOTS) { index ->
            Box(
                Modifier.size(size).drawBehind {
                    val light = lightOf(turn.value - index * FULL_TURN / DOTS)
                    drawCircle(colour, alpha = light)
                },
            )
        }
    }
}

/** From [FAINTEST] at half a turn to 1 at none. */
private fun lightOf(angle: Float): Float = FAINTEST + (1 - FAINTEST) * abs(angle.mod(FULL_TURN) - HALF_TURN) / HALF_TURN
