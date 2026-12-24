package com.vibeskoding.familiar.app

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import android.view.Menu
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.window.layout.WindowInfoTracker
import com.vibeskoding.familiar.app.shell.LocalDataGate
import com.vibeskoding.familiar.app.shell.PlaceLink
import com.vibeskoding.familiar.app.shell.Shell
import com.vibeskoding.familiar.app.shell.ShellModel
import com.vibeskoding.familiar.app.shell.forSystemHelper
import com.vibeskoding.familiar.core.layout.Fold
import com.vibeskoding.familiar.ui.system.component.LocalFold
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlin.system.exitProcess
import androidx.compose.ui.input.key.KeyEvent as ComposeKeyEvent

/** The single activity. It handles every change of size, fold and keyboard itself, so nothing is built again. */
class MainActivity : ComponentActivity() {
    private val shell: ShellModel by viewModels(::extrasWithoutTheIntent) {
        viewModelFactory { initializer { ShellModel(createSavedStateHandle()) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A restored activity still has its first intent; the person may have gone elsewhere since.
        if (savedInstanceState == null) shell.openLink(PlaceLink.placesOf(intent))
        val app = application as FamiliarApplication
        val graph = app.graph
        setContent {
            val appearance by remember { appearances(app.platform.settings) }
                .collectAsStateWithLifecycle(initialValue = null)
            // Nothing is drawn before the choice is read, so no frame has another look (US-240.7).
            val chosen = appearance ?: return@setContent
            CompositionLocalProvider(LocalFold provides currentFold()) {
                FamiliarTheme(density = chosen.density, chatLineHeight = chosen.chatLineHeight) {
                    graph.Locked {
                        LocalDataGate(app.platform.localData, ::startAgain) {
                            graph.Setup {
                                Shell(shell, graph.features, graph.notices, graph::placesOnScreen)
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * The library starts a saved state from the extras of the intent, and any app may start this activity: its extras
     * would be read as the open places of the shell. Only [PlaceLink] reads an intent.
     */
    private fun extrasWithoutTheIntent(): CreationExtras =
        MutableCreationExtras(defaultViewModelCreationExtras).apply { set(DEFAULT_ARGS_KEY, Bundle()) }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shell.openLink(PlaceLink.placesOf(intent))
    }

    /** A key that no view used, also while nothing has the focus: a shortcut, or Esc for the support pane. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = shell.shortcuts.handle(ComposeKeyEvent(event)) ||
        (keyCode == KeyEvent.KEYCODE_ESCAPE && shell.closeTool()) ||
        super.onKeyDown(keyCode, event)

    override fun onProvideKeyboardShortcuts(data: MutableList<KeyboardShortcutGroup>, menu: Menu?, deviceId: Int) {
        super.onProvideKeyboardShortcuts(data, menu, deviceId)
        data += shell.shortcuts.forSystemHelper(this)
    }

    /** Ends this process and starts a new one, which opens the emptied store. */
    private fun startAgain() {
        startActivity(Intent.makeRestartActivityTask(componentName))
        exitProcess(0)
    }

    @Composable
    private fun currentFold(): Fold? {
        val layouts = remember { WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this) }
        val layout by layouts.collectAsStateWithLifecycle(initialValue = null)
        val width = LocalWindowInfo.current.containerSize.width
        val window = WindowMeasure(LocalDensity.current, LocalLayoutDirection.current, width)
        return layout?.let { separatingFold(it, window) }
    }
}
