package com.vibeskoding.familiar.app.files

import android.content.ClipData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibeskoding.familiar.adapter.cli.files.CliPlaces
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.app.presentation.files.ExplorerModel
import com.vibeskoding.familiar.app.presentation.files.ProjectAccess
import com.vibeskoding.familiar.app.ui.files.ExplorerActions
import com.vibeskoding.familiar.app.ui.files.ExplorerScreen
import com.vibeskoding.familiar.core.session.SessionRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The screens of the files feature, built from the ports of the app. */
internal class FilesFeature(private val services: AppServices) : Feature {
    private val pending = PendingFeature(setOf(Destination.FileView::class, Destination.Changes::class))
    private val projects by lazy { ProjectAccess(services.connections, services.sessions, CliPlaces()) }

    override fun owns(destination: Destination): Boolean = destination is Destination.Files || pending.owns(destination)

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        if (destination is Destination.Files) {
            Explorer(destination.session, navigator, modifier)
        } else {
            pending.Content(destination, navigator, modifier)
        }
    }

    @Composable
    private fun Explorer(session: SessionRef, navigator: Navigator, modifier: Modifier) {
        val model = viewModel(key = "files-$session") {
            ExplorerModel(
                open = { projects.open(session) },
                activity = services.activity.newItems(session).map { },
                compute = Dispatchers.Default,
            )
        }
        val state by model.state.collectAsStateWithLifecycle()
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(model, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { model.keepFresh() }
        }
        LaunchedEffect(model) {
            model.openFiles.collect { navigator.open(Destination.FileView(session, it)) }
        }
        val copy = rememberCopy()
        val scope = rememberCoroutineScope()
        val actions = ExplorerActions(
            onBack = navigator::back,
            onChanges = { navigator.open(Destination.Changes(session)) },
            onCopyPath = { copy(it.path) },
            onMention = { node ->
                scope.launch { services.prompts.draft(session, "@${node.path} ") }
                navigator.open(Destination.Chat(session))
            },
        )
        ExplorerScreen(state, model::onEvent, actions, modifier)
    }
}

/** Puts a text on the clipboard of the phone. */
@Composable
internal fun rememberCopy(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return { text ->
        scope.launch { clipboard.setClipEntry(ClipData.newPlainText(null, text).toClipEntry()) }
    }
}
