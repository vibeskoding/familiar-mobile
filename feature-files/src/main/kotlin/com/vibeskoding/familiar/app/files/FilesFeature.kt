package com.vibeskoding.familiar.app.files

import android.content.ClipData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vibeskoding.familiar.adapter.cli.files.CliPlaces
import com.vibeskoding.familiar.app.adapter.files.IsolatedPictureDecoder
import com.vibeskoding.familiar.app.adapter.files.JvmTextCodec
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.app.presentation.files.Consents
import com.vibeskoding.familiar.app.presentation.files.ExplorerModel
import com.vibeskoding.familiar.app.presentation.files.FileModel
import com.vibeskoding.familiar.app.presentation.files.FileTools
import com.vibeskoding.familiar.app.presentation.files.ProjectAccess
import com.vibeskoding.familiar.app.ui.files.ExplorerActions
import com.vibeskoding.familiar.app.ui.files.ExplorerScreen
import com.vibeskoding.familiar.app.ui.files.FileActions
import com.vibeskoding.familiar.app.ui.files.FileScreen
import com.vibeskoding.familiar.app.ui.files.LinkSheet
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.linkedPath
import com.vibeskoding.familiar.core.session.SessionRef
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The screens of the files feature, built from the ports of the app. */
internal class FilesFeature(
    private val services: AppServices,
    private val compute: CoroutineDispatcher = Dispatchers.Default,
) : Feature {
    private val pending = PendingFeature(setOf(Destination.Changes::class))
    private val pictures by lazy { IsolatedPictureDecoder(services.platform.context, compute) }
    private val projects by lazy { ProjectAccess(services.connections, services.sessions, CliPlaces()) }

    /** What the person agreed to open, by session, until the app ends. */
    private val consents = mutableMapOf<SessionRef, Consents>()

    private fun consentsOf(session: SessionRef) = consents.getOrPut(session, ::Consents)

    override fun owns(destination: Destination): Boolean =
        destination is Destination.Files || destination is Destination.FileView || pending.owns(destination)

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        if (destination is Destination.Files) {
            Explorer(destination.session, navigator, modifier)
        } else if (destination is Destination.FileView) {
            File(destination, navigator, modifier)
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
                compute = compute,
                consents = consentsOf(session),
            )
        }
        val state by model.state.collectAsStateWithLifecycle()
        WhileInView(model) { model.keepFresh() }
        LaunchedEffect(model) {
            model.openFiles.collect { navigator.open(Destination.FileView(session, it)) }
        }
        val copy = rememberCopy()
        val mention = rememberMention(session, navigator)
        val actions = ExplorerActions(
            onBack = navigator::back,
            onChanges = { navigator.open(Destination.Changes(session)) },
            onCopyPath = { copy(it.path) },
            onMention = mention,
        )
        ExplorerScreen(state, model::onEvent, actions, modifier)
    }

    @Composable
    private fun File(target: Destination.FileView, navigator: Navigator, modifier: Modifier) {
        val session = target.session
        val model = viewModel(key = "file-$session-${target.path}") {
            val tools = FileTools(
                open = { projects.open(session) },
                activity = services.activity.newItems(session).map { },
                codec = JvmTextCodec(),
                pictures = pictures,
                compute = compute,
                consents = consentsOf(session),
            )
            FileModel(target.path, target.line, tools)
        }
        val state by model.state.collectAsStateWithLifecycle()
        WhileInView(model) { model.keepFresh() }
        var address by rememberSaveable { mutableStateOf<String?>(null) }
        val copy = rememberCopy()
        val actions = FileActions(
            onBack = navigator::back,
            onCopy = copy,
            onMention = rememberMention(session, navigator),
            onLink = { link ->
                val path = linkedPath(target.path, link)
                if (path == null) address = link else navigator.open(Destination.FileView(session, path))
            },
            drawPicture = { picture, label -> DrawPicture(picture, label) },
        )
        FileScreen(target.path.substringAfterLast('/'), state, model::onEvent, actions, modifier)
        address?.let { LinkSheet(it, copy) { address = null } }
    }

    /** Puts the path of a file into the message box and shows it there. */
    @Composable
    private fun rememberMention(session: SessionRef, navigator: Navigator): (FileNode) -> Unit {
        val scope = rememberCoroutineScope()
        return { node ->
            scope.launch { services.prompts.draft(session, "@${node.path} ") }
            navigator.open(Destination.Chat(session))
        }
    }
}

/** Runs [work] while the screen of [key] is in view. */
@Composable
private fun WhileInView(key: Any, work: suspend () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(key, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { work() } }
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
