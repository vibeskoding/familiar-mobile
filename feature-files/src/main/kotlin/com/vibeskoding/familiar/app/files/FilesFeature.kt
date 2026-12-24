package com.vibeskoding.familiar.app.files

import android.content.ClipData
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.vibeskoding.familiar.app.adapter.files.DocumentCopies
import com.vibeskoding.familiar.app.adapter.files.FileDrafts
import com.vibeskoding.familiar.app.adapter.files.IsolatedPictureDecoder
import com.vibeskoding.familiar.app.adapter.files.JvmTextCodec
import com.vibeskoding.familiar.app.adapter.files.sha256Of
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.app.presentation.files.Consents
import com.vibeskoding.familiar.app.presentation.files.Decoders
import com.vibeskoding.familiar.app.presentation.files.EditorModel
import com.vibeskoding.familiar.app.presentation.files.EditorTools
import com.vibeskoding.familiar.app.presentation.files.ExplorerModel
import com.vibeskoding.familiar.app.presentation.files.FileEvent
import com.vibeskoding.familiar.app.presentation.files.FileModel
import com.vibeskoding.familiar.app.presentation.files.FileTools
import com.vibeskoding.familiar.app.presentation.files.ProjectAccess
import com.vibeskoding.familiar.app.presentation.files.TextTools
import com.vibeskoding.familiar.app.ui.files.EditorScreen
import com.vibeskoding.familiar.app.ui.files.ExplorerActions
import com.vibeskoding.familiar.app.ui.files.ExplorerScreen
import com.vibeskoding.familiar.app.ui.files.FileActions
import com.vibeskoding.familiar.app.ui.files.FileScreen
import com.vibeskoding.familiar.app.ui.files.LinkSheet
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.TextEncoding
import com.vibeskoding.familiar.core.files.linkedPath
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.host.files.DraftKey
import com.vibeskoding.familiar.host.files.DraftStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Unsaved edits, in the private storage of the app. */
private const val DRAFTS_FOLDER = "drafts"

/** The picker keeps the name of the file as it is only for this type. */
private const val COPY_TYPE = "application/octet-stream"

/** The screens of the files feature, built from the ports of the app. */
internal class FilesFeature(
    private val services: AppServices,
    private val compute: CoroutineDispatcher = Dispatchers.Default,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : Feature {
    private val pending = PendingFeature(setOf(Destination.Changes::class))
    private val pictures by lazy { IsolatedPictureDecoder(services.platform.context, compute) }

    /** The first use starts the clean-up. */
    val drafts: DraftStore by lazy {
        FileDrafts(services.platform.context.filesDir.resolve(DRAFTS_FOLDER), io).also(::keepWithComputers)
    }
    private val projects by lazy { ProjectAccess(services.connections, services.sessions, CliPlaces()) }

    /** Drafts follow the computers of the phone: what belongs to a removed one is deleted, now and later. */
    private fun keepWithComputers(store: DraftStore) {
        services.platform.scope.launch {
            services.platform.computers.computers().collect { known ->
                known.getOrNull()?.let { all -> store.keepOnly(all.map { it.id }.toSet()) }
            }
        }
    }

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
            FileOrEditor(destination, navigator, modifier)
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

    /** The number of the edit gives each one a new state; the finished one before it holds nothing any more. */
    @Composable
    private fun FileOrEditor(target: Destination.FileView, navigator: Navigator, modifier: Modifier) {
        var encoding by rememberSaveable(target.path) { mutableStateOf<TextEncoding?>(null) }
        var edits by rememberSaveable(target.path) { mutableIntStateOf(0) }
        val chosen = encoding
        if (chosen == null) {
            File(target, navigator, { encoding = it }, modifier)
        } else {
            val close = {
                encoding = null
                edits++
                Unit
            }
            Editor(target, chosen, edits, close, modifier)
        }
    }

    @Composable
    private fun Editor(
        target: Destination.FileView,
        encoding: TextEncoding,
        number: Int,
        onClose: () -> Unit,
        modifier: Modifier,
    ) {
        val session = target.session
        val model = viewModel(key = "edit-$session-${target.path}-$number") {
            val platform = services.platform
            val tools = EditorTools(
                open = { projects.open(session) },
                text = TextTools(JvmTextCodec(), ::sha256Of),
                drafts = drafts,
                clock = platform.clock,
                consents = consentsOf(session),
                agentWorks = { projects.isAgentWorking(session) },
            )
            EditorModel(DraftKey(session.computerId, target.path), encoding, tools)
        }
        val state by model.state.collectAsStateWithLifecycle()
        EditorScreen(target.path.substringAfterLast('/'), state, model::onEvent, onClose, modifier)
    }

    @Composable
    private fun File(
        target: Destination.FileView,
        navigator: Navigator,
        onEdit: (TextEncoding) -> Unit,
        modifier: Modifier,
    ) {
        val session = target.session
        val model = viewModel(key = "file-$session-${target.path}") {
            val tools = FileTools(
                open = { projects.open(session) },
                activity = services.activity.newItems(session).map { },
                decoders = Decoders(JvmTextCodec(), pictures),
                copies = DocumentCopies(services.platform.context.contentResolver, io),
                compute = compute,
                consents = consentsOf(session),
            )
            FileModel(target.path, target.line, tools)
        }
        val state by model.state.collectAsStateWithLifecycle()
        WhileInView(model) { model.keepFresh() }
        var address by rememberSaveable { mutableStateOf<String?>(null) }
        val copy = rememberCopy()
        val picker = rememberLauncherForActivityResult(CreateDocument(COPY_TYPE)) { place ->
            if (place != null) model.onEvent(FileEvent.SaveCopy(place.toString()))
        }
        val actions = FileActions(
            onBack = navigator::back,
            onCopy = copy,
            onMention = rememberMention(session, navigator),
            onEdit = { onEdit(state.text.encoding) },
            onSaveCopy = { picker.launch(visibleText(it.name)) },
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
