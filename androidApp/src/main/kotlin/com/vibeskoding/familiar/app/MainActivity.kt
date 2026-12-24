package com.vibeskoding.familiar.app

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
import androidx.window.layout.WindowLayoutInfo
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
        val graph = (application as FamiliarApplication).graph
        setContent {
            CompositionLocalProvider(LocalFold provides currentFold()) {
                FamiliarTheme { Shell(shell, graph.features, graph.notices) }
            }
        }
    }

    /** A shortcut comes first; Esc closes the support pane only when nothing on the screen used it. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val isEscape = event.keyCode == KeyEvent.KEYCODE_ESCAPE && event.action == KeyEvent.ACTION_DOWN
        return shell.shortcuts.handle(ComposeKeyEvent(event)) ||
            super.dispatchKeyEvent(event) ||
            (isEscape && shell.closeTool())
    }

    @Composable
    private fun currentFold(): Fold? {
        val layouts = remember { WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this) }
        val layout by layouts.collectAsStateWithLifecycle(WindowLayoutInfo(emptyList()))
        val width = LocalWindowInfo.current.containerSize.width
        return separatingFold(layout, WindowMeasure(LocalDensity.current, LocalLayoutDirection.current, width))
    }
}
