package com.vibeskoding.familiar.app.ui.sessions

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlin.math.roundToInt

/** The icon moves half as far as the finger, which feels like pulling against a spring. */
private const val RESISTANCE = 0.5f

/**
 * Lets the person pull the list in [content] down to read it again (US-017.9). The same action is in the "More
 * actions" menu, so nothing depends on the gesture.
 */
@Composable
internal fun PullToRefresh(onRefresh: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val latest by rememberUpdatedState(onRefresh)
    val distance = with(LocalDensity.current) { ControlTokens.hitTouch.toComposeDp().toPx() }
    val pull = remember(distance) { PullState(distance) { latest() } }
    Box(modifier.nestedScroll(pull)) {
        content()
        if (pull.pulled > 0f) {
            FamiliarIconImage(
                icon = FamiliarIcon.Refresh,
                label = null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset { IntOffset(0, pull.pulled.roundToInt()) }
                    .alpha(pull.progress),
                colour = FamiliarTheme.palette.accent.accent,
            )
        }
    }
}

/** Follows a finger that goes on pulling after the list has reached its top. */
private class PullState(private val distance: Float, private val onRefresh: () -> Unit) : NestedScrollConnection {
    var pulled by mutableFloatStateOf(0f)
        private set

    val progress: Float get() = pulled / distance

    /** Moving back up first takes back the pull, before the list scrolls. */
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val back = if (available.y < 0f) available.y.coerceAtLeast(-pulled) else 0f
        pulled += back
        return Offset(0f, back)
    }

    /** Only a finger pulls: a fling that ends at the top is no wish to refresh. */
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val isPull = source == NestedScrollSource.UserInput && available.y > 0f
        if (isPull) pulled = (pulled + available.y * RESISTANCE).coerceAtMost(distance)
        return if (isPull) Offset(0f, available.y) else Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        val isFarEnough = pulled >= distance
        pulled = 0f
        if (isFarEnough) onRefresh()
        return Velocity.Zero
    }
}
