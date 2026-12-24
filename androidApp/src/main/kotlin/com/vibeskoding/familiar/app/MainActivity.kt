package com.vibeskoding.familiar.app

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.window.layout.WindowInfoTracker
import com.vibeskoding.familiar.app.shell.PlaceLink
import com.vibeskoding.familiar.app.shell.Shell
import com.vibeskoding.familiar.app.shell.ShellModel
import com.vibeskoding.familiar.core.layout.Fold
import com.vibeskoding.familiar.ui.system.component.LocalFold
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import androidx.compose.ui.input.key.KeyEvent as ComposeKeyEvent

/** The single activity. It handles every change of size, fold and keyboard itself, so nothing is built again. */
class MainActivity : ComponentActivity() {
    private val shell: ShellModel by viewModels {
        viewModelFactory { initializer { ShellModel(createSavedStateHandle()) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // A restored activity still has its first intent; the person may have gone elsewhere since.
        if (savedInstanceState == null) shell.openLink(PlaceLink.placesOf(intent))
        val graph = (application as FamiliarApplication).graph
        setContent {
            CompositionLocalProvider(LocalFold provides currentFold()) {
                FamiliarTheme {
                    graph.Locked { Shell(shell, graph.features, graph.notices) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shell.openLink(PlaceLink.placesOf(intent))
    }

    /** A key that no view used, also while nothing has the focus: a shortcut, or Esc for the support pane. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = shell.shortcuts.handle(ComposeKeyEvent(event)) ||
        (keyCode == KeyEvent.KEYCODE_ESCAPE && shell.closeTool()) ||
        super.onKeyDown(keyCode, event)

    @Composable
    private fun currentFold(): Fold? {
        val layouts = remember { WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this) }
        val layout by layouts.collectAsStateWithLifecycle(initialValue = null)
        val width = LocalWindowInfo.current.containerSize.width
        val window = WindowMeasure(LocalDensity.current, LocalLayoutDirection.current, width)
        return layout?.let { separatingFold(it, window) }
    }
}
