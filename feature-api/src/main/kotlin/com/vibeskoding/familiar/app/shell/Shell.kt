package com.vibeskoding.familiar.app.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import com.vibeskoding.familiar.app.feature.AppShortcut
import com.vibeskoding.familiar.app.feature.AppSlot
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.OnShortcut
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.PaneTokens
import com.vibeskoding.familiar.core.layout.ShellPanes
import com.vibeskoding.familiar.core.layout.Span
import com.vibeskoding.familiar.core.layout.WindowShape
import com.vibeskoding.familiar.core.layout.shellPanes
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.ui.system.component.LocalMessages
import com.vibeskoding.familiar.ui.system.component.MessageHost
import com.vibeskoding.familiar.ui.system.component.currentWindowShape
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toTokenDp

/** The least a list must show of a line of text (LS-35). */
private const val LIST_MIN_CHARACTERS = 24

/** An entry of the stack and where its pane stands. */
private data class PlacedEntry(val entry: Entry, val at: Span, val navigator: Navigator)

/**
 * The app in the current [window]: its panes, its keyboard shortcuts and the messages above them. [notices] is drawn
 * at the top, for what concerns the whole app, such as an update, and the panes start under it. [onPlaces] gets the
 * places the panes draw whenever they change, and an empty list while the app is not on the screen.
 */
@Composable
fun Shell(
    model: ShellModel,
    features: List<Feature>,
    notices: AppSlot,
    onPlaces: (List<Destination>) -> Unit,
    window: WindowShape = currentWindowShape(),
) {
    val shortcuts = model.shortcuts
    var isHelpShown by rememberSaveable { mutableStateOf(false) }
    ShortcutScope(shortcuts) {
        ShellShortcuts(model) { isHelpShown = true }
        var noticeHeight by remember { mutableIntStateOf(0) }
        val room = with(LocalDensity.current) { noticeHeight.toDp() }
        CompositionLocalProvider(LocalNoticeRoom provides room) { Panes(model, features, onPlaces, window) }
        val navigator = remember(model) { ShellMoves(model, showDrawer = {}).fromSupport }
        val above = Modifier.align(Alignment.TopCenter).safeDrawingPadding().onSizeChanged { noticeHeight = it.height }
            // Opaque, so that the line between two panes does not run through a message.
            .background(FamiliarTheme.palette.surface.background.toColor())
        // The box stays when there is no message, so its height goes back to nothing.
        Box(above) { notices.Content(navigator, Modifier) }
        MessageHost(LocalMessages.current, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
        if (isHelpShown) ShortcutSheet(shortcuts.bound, onDismiss = { isHelpShown = false })
    }
}

/** What a shortcut does wherever the person is; a feature adds its own with `OnShortcut`. */
@Composable
private fun ShellShortcuts(model: ShellModel, showHelp: () -> Unit) {
    val session = (model.stack.main?.place as? Destination.Chat)?.session
    OnShortcut(AppShortcut.NewSession) { model.move { it.open(Destination.NewSession) } }
    OnShortcut(AppShortcut.Sidebar, action = model::toggleSidebar)
    OnShortcut(AppShortcut.ShowShortcuts, action = showHelp)
    OnShortcut(AppShortcut.Terminal, enabled = session != null) {
        session?.let { open -> model.move { it.openTool(Destination.Terminal(open)) } }
    }
    OnShortcut(AppShortcut.Files, enabled = session != null) {
        session?.let { open -> model.move { it.openTool(Destination.Files(open)) } }
    }
}

/**
 * The adaptive frame of the app (TE-154, TE-159, TE-147): the session list, the main pane and the support pane, placed
 * by [shellPanes] for the current window. A pane keeps its state when it moves, because it is the same composition.
 */
@Composable
private fun Panes(
    model: ShellModel,
    features: List<Feature>,
    onPlaces: (List<Destination>) -> Unit,
    window: WindowShape,
) {
    val stack = model.stack
    val panes = shellPanes(window, stack.open, model.sidebar, listMinimum())
    var drawer by rememberSaveable { mutableStateOf(false) }
    val drawerFits = panes.list == null
    val moves = remember(model) { ShellMoves(model) { drawer = it } }
    moves.listIsBeside = !drawerFits
    val states = rememberSaveableStateHolder()
    ForgetClosedPlaces(stack) { states.removeState(it) }
    val shown = placed(panes, stack, moves)
    ReportPlaces(shown.map { it.entry.place }, onPlaces)
    BackHandler(enabled = stack.canGoBack || drawer) { if (drawer && drawerFits) drawer = false else moves.back() }

    Box(
        Modifier.fillMaxSize().background(FamiliarTheme.palette.surface.background.toColor())
            .openDrawerFromEdge(enabled = drawerFits && !drawer) { drawer = true }
            .onKeyEvent { it.key == Key.Escape && it.type == KeyEventType.KeyDown && model.closeTool() },
    ) {
        shown.forEach { (entry, at, navigator) ->
            key(entry.id) {
                Pane(at, heightOf(entry.place, features, panes, window), window) {
                    EntryScope(entry, model, states) { Draw(features, entry.place, navigator) }
                }
            }
        }
        if (stack.main == null) panes.main?.let { NothingOpen(it, panes.down, window) }
        if (drawer && drawerFits) {
            Drawer(onClose = { drawer = false }) {
                val at = Span(Dp.of(0), minOf(PaneTokens.drawerMax, window.width * PaneTokens.DRAWER_SHARE))
                Pane(at, panes.down, window) {
                    EntryScope(stack.home, model, states) { Draw(features, stack.home.place, moves.fromList) }
                }
            }
        }
    }
}

@Composable
private fun Draw(features: List<Feature>, place: Destination, navigator: Navigator) {
    val owner = remember(features, place) { ownerOf(features, place) }
    owner.Content(place, navigator, Modifier.fillMaxSize())
}

/** On a table a place with a dock reaches below the fold; the others stay above it. */
private fun heightOf(place: Destination, features: List<Feature>, panes: ShellPanes, window: WindowShape): Span =
    if (ownerOf(features, place).hasDock(place)) window.area.down else panes.down

private fun ownerOf(features: List<Feature>, place: Destination): Feature = features.first { it.owns(place) }

private fun placed(panes: ShellPanes, stack: PlaceStack, moves: ShellMoves): List<PlacedEntry> = listOfNotNull(
    panes.list?.let { PlacedEntry(stack.home, it, moves.fromList) },
    panes.main?.let { at -> stack.main?.let { PlacedEntry(it, at, moves.fromMain) } },
    panes.support?.let { at -> stack.support?.let { PlacedEntry(it, at, moves.fromSupport) } },
)

/** What "open" and "back" mean depends on the pane that asks. */
@Stable
private class ShellMoves(private val model: ShellModel, private val showDrawer: (Boolean) -> Unit) {
    var listIsBeside = false

    val fromList = navigator { place ->
        showDrawer(false)
        model.move { it.openFromHome(place) }
    }
    val fromMain = navigator { place ->
        model.move { if (PlaceStack.kindOf(place) == null) it.open(place) else it.openTool(place) }
    }
    val fromSupport = navigator { place -> model.move { it.open(place) } }

    fun back() = model.move(PlaceStack::back)

    /** Asking for the list never leaves the place: it opens the drawer, or folds the sidebar to a rail and back. */
    private fun navigator(go: (Destination) -> Unit) = object : Navigator {
        override fun open(destination: Destination) = when {
            destination != Destination.Sessions -> go(destination)
            listIsBeside -> model.toggleSidebar()
            else -> showDrawer(true)
        }

        override fun back() = this@ShellMoves.back()

        override fun sessionBecame(former: SessionRef, next: SessionRef) = model.move {
            it.sessionBecame(former, next)
        }
    }
}

/** Drops the saved scroll and text of the places that left the stack. */
@Composable
private fun ForgetClosedPlaces(stack: PlaceStack, forget: (Long) -> Unit) {
    val known = remember { mutableSetOf<Long>() }
    LaunchedEffect(stack) {
        val open = stack.entries.map { it.id }.toSet()
        (known - open).forEach(forget)
        known.clear()
        known += open
    }
}

/** The width of [LIST_MIN_CHARACTERS] characters at the person's text size. */
@Composable
private fun listMinimum(): Dp {
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val density = LocalDensity.current
    val style = TextRole.Row.style
    return remember(measurer, density, style) {
        val pixels = measurer.measure("0".repeat(LIST_MIN_CHARACTERS), style).size.width
        with(density) { pixels.toDp() }.toTokenDp()
    }
}
