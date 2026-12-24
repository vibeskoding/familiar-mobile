package com.vibeskoding.familiar.app.shell

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.vibeskoding.familiar.app.feature.R
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.PaneTokens
import com.vibeskoding.familiar.core.layout.Span
import com.vibeskoding.familiar.core.layout.WindowShape
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The height that the messages above the panes take; a pane at the top of the window starts its content under it. */
internal val LocalNoticeRoom = compositionLocalOf { 0.dp }

/**
 * One pane at [across] and [down] of the [window]. It keeps clear of the system bars only on the sides where it touches
 * the edge of the window, and a line marks where it meets the pane before it.
 */
@Composable
internal fun Pane(across: Span, down: Span, window: WindowShape, content: @Composable BoxScope.() -> Unit) {
    val surface = FamiliarTheme.palette.surface
    val first = across.start <= Dp.of(0)
    val line = surface.border.toColor()
    var sides = WindowInsetsSides.Top
    if (down.end >= window.height) sides += WindowInsetsSides.Bottom
    if (first) sides += WindowInsetsSides.Start
    if (across.end >= window.width) sides += WindowInsetsSides.End
    val room = if (down.start <= Dp.of(0)) LocalNoticeRoom.current else 0.dp
    Box(
        modifier = Modifier
            .offset(across.start.toComposeDp(), down.start.toComposeDp())
            .width(across.size.toComposeDp())
            .height(down.size.toComposeDp())
            .background(surface.background.toColor())
            .drawBehind {
                val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width
                if (!first) drawLine(line, Offset(x, 0f), Offset(x, size.height))
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(sides))
            .padding(top = room)
            .focusGroup()
            .semantics { isTraversalGroup = true },
        content = content,
    )
}

/** Beside the list while nothing is open. */
@Composable
internal fun NothingOpen(across: Span, down: Span, window: WindowShape) {
    Pane(across, down, window) {
        FamiliarText(
            text = stringResource(R.string.api_nothing_open),
            modifier = Modifier.align(Alignment.Center),
            colour = FamiliarTheme.palette.surface.foregroundMuted,
        )
    }
}

/** The list over an open session on a narrow window; a tap beside it closes it. */
@Composable
internal fun Drawer(onClose: () -> Unit, list: @Composable () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.fillMaxSize()
            .background(FamiliarTheme.palette.surface.scrim.toColor())
            .clickable(interaction, indication = null, onClick = onClose)
            .clearAndSetSemantics { },
    )
    list()
}

/** Opens the drawer with a drag from the leading edge towards the middle; every other touch is left alone. */
@Composable
internal fun Modifier.openDrawerFromEdge(enabled: Boolean, onOpen: () -> Unit): Modifier {
    if (!enabled) return this
    val inwards = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1 else -1
    val open by rememberUpdatedState(onOpen)
    return pointerInput(inwards) {
        val edge = PaneTokens.drawerEdge.toComposeDp().toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val fromEdge = if (inwards > 0) down.position.x else size.width - down.position.x
            if (fromEdge <= edge && isDraggedTowards(inwards, down.id)) open()
        }
    }
}

private suspend fun AwaitPointerEventScope.isDraggedTowards(direction: Int, pointer: PointerId): Boolean {
    var isTowards = false
    awaitHorizontalTouchSlopOrCancellation(pointer) { change, over ->
        isTowards = over * direction > 0
        if (isTowards) change.consume()
    }
    return isTowards
}

/** Gives [content] the state of its entry: saved scroll and text, and view models that end with the entry. */
@Composable
internal fun EntryScope(
    entry: Entry,
    model: ShellModel,
    states: SaveableStateHolder,
    content: @Composable () -> Unit,
) {
    val application = LocalContext.current.applicationContext as Application
    val owner = remember(entry.id, model) { EntryOwner(model.storeOf(entry), application) }
    DisposableEffect(entry.id, model) {
        model.shown(entry)
        onDispose { model.hidden(entry) }
    }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
        states.SaveableStateProvider(entry.id, content)
    }
}

/**
 * The view model owner of one entry. It offers the application but no saved-state handle: two visits of the same screen
 * would write over each other. A view model that must outlive the process keeps its text in `PhoneState`.
 */
private class EntryOwner(override val viewModelStore: ViewModelStore, application: Application) :
    ViewModelStoreOwner,
    HasDefaultViewModelProviderFactory {
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory =
        ViewModelProvider.AndroidViewModelFactory.getInstance(application)

    override val defaultViewModelCreationExtras: CreationExtras = MutableCreationExtras().apply {
        set(ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY, application)
    }
}
