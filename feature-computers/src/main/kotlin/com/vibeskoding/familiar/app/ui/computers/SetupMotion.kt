package com.vibeskoding.familiar.app.ui.computers

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import com.vibeskoding.familiar.app.computers.R
import com.vibeskoding.familiar.core.computer.SetupPlace
import com.vibeskoding.familiar.core.computer.SetupStep
import com.vibeskoding.familiar.core.design.CapTokens
import com.vibeskoding.familiar.core.design.ControlTokens
import com.vibeskoding.familiar.core.design.MotionTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The most particles the last step may throw (US-010.4). */
internal const val PARTICLES = 24

/** How long the particles fly: long enough to be seen, short enough not to be waited for. */
private const val CELEBRATION_MILLIS = 1_200

/** Particles leave in turn at near, middle and far distances, so that they do not fly as one ring. */
private const val REACHES = 3

/** Where the particles start, as a share of the height: about where the title of the last step stands. */
private const val ORIGIN_HEIGHT = 0.3f

internal const val CELEBRATION_TAG = "setup-celebration"
internal const val STEP_DONE_TAG = "setup-step-done"

/** Android's "remove animations": Compose then ends every animation at once, and decoration is left out. */
@Composable
internal fun isMotionReduced(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}

/** The dots of the steps, filled up to the place; a screen reader hears "Step 3 of 7" instead. */
@Composable
internal fun StepDots(place: SetupPlace, modifier: Modifier = Modifier) {
    val spoken = stringResource(R.string.computers_setup_step, place.position, place.count)
    Row(
        modifier = modifier.padding(top = SpacingTokens.block.toComposeDp()).clearAndSetSemantics {
            contentDescription = spoken
            liveRegion = LiveRegionMode.Polite
        },
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.inline.toComposeDp()),
    ) {
        val palette = FamiliarTheme.palette
        repeat(place.count) { index ->
            val wanted = if (index < place.position) palette.accent.accent else palette.surface.foregroundMuted
            val colour by animateColorAsState(wanted.toColor(), tween(MotionTokens.medium.value.toInt()), "dot")
            Box(Modifier.size(SpacingTokens.s2.toComposeDp()).background(colour, CircleShape))
        }
    }
}

/**
 * The mark of the app with one friendly line for the step (US-010.4). The steps that ask a security question speak
 * calmly and show no check (US-010.5). A step that was completed shows a check that grows in.
 */
@Composable
internal fun GuideLine(step: SetupStep, position: Int, modifier: Modifier = Modifier) {
    val first = remember { mutableIntStateOf(position) }
    var reached by remember { mutableIntStateOf(position) }
    var completedOne by remember { mutableStateOf(false) }
    LaunchedEffect(position) {
        if (position != reached) completedOne = position > reached
        reached = position
    }
    Row(
        modifier = modifier
            .widthIn(max = CapTokens.dialog.toComposeDp())
            .padding(horizontal = SpacingTokens.edgeWide.toComposeDp(), vertical = SpacingTokens.block.toComposeDp()),
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.inline.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(ControlTokens.buttonVisual.toComposeDp()), Alignment.BottomEnd) {
            AppMark(Modifier.matchParentSize())
            if (completedOne && !step.isCalm && first.intValue != position) DoneCheck(position)
        }
        FamiliarText(
            text = stringResource(guideOf(step)),
            role = TextRole.Meta,
            colour = FamiliarTheme.palette.surface.foregroundMuted,
        )
    }
}

@Composable
private fun DoneCheck(position: Int) {
    val grown = remember(position) { Animatable(0f) }
    LaunchedEffect(grown) { grown.animateTo(1f, tween(MotionTokens.slow.value.toInt())) }
    Box(Modifier.scale(grown.value).testTag(STEP_DONE_TAG)) {
        FamiliarIconImage(FamiliarIcon.Check, label = null, colour = FamiliarTheme.palette.accent.success)
    }
}

/** The icon of the app as Android shows it, so this module needs no artwork of its own. */
@Composable
private fun AppMark(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val icon = remember(context) { context.packageManager.getApplicationIcon(context.applicationInfo) }
    Canvas(modifier) {
        drawIntoCanvas {
            icon.setBounds(0, 0, size.width.toInt(), size.height.toInt())
            icon.draw(it.nativeCanvas)
        }
    }
}

private val SetupStep.isCalm: Boolean
    get() = when (this) {
        is SetupStep.Identity, is SetupStep.Approvals -> true

        SetupStep.Hello, SetupStep.AddComputer, is SetupStep.Key, is SetupStep.CheckUp, is SetupStep.Done -> false
    }

private fun guideOf(step: SetupStep): Int = when (step) {
    SetupStep.Hello -> R.string.computers_guide_hello
    SetupStep.AddComputer -> R.string.computers_guide_computer
    is SetupStep.Identity -> R.string.computers_guide_identity
    is SetupStep.Key -> R.string.computers_guide_key
    is SetupStep.CheckUp -> R.string.computers_guide_check
    is SetupStep.Approvals -> R.string.computers_guide_approvals
    is SetupStep.Done -> R.string.computers_guide_done
}

/** One short burst of particles over the last step; nothing at all under reduced motion. */
@Composable
internal fun Celebration(modifier: Modifier = Modifier) {
    if (isMotionReduced()) return
    val flight = remember { Animatable(0f) }
    var isOver by remember { mutableStateOf(false) }
    LaunchedEffect(flight) {
        flight.animateTo(1f, tween(CELEBRATION_MILLIS, easing = LinearEasing))
        isOver = true
    }
    if (isOver) return
    val palette = FamiliarTheme.palette
    val colours = listOf(palette.accent.accent, palette.accent.success, palette.accent.warning).map { it.toColor() }
    val dot = SpacingTokens.tight.toComposeDp()
    Canvas(modifier.testTag(CELEBRATION_TAG)) {
        val gone = flight.value
        val origin = Offset(size.width / 2, size.height * ORIGIN_HEIGHT)
        repeat(PARTICLES) { index ->
            val angle = 2 * PI * index / PARTICLES
            val reach = size.minDimension / 2 * (1 + index % REACHES) / REACHES * gone
            val at = origin + Offset((cos(angle) * reach).toFloat(), (sin(angle) * reach).toFloat())
            drawCircle(colours[index % colours.size], dot.toPx(), at, alpha = 1f - gone)
        }
    }
}
