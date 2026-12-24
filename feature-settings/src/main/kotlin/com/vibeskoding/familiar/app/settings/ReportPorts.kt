package com.vibeskoding.familiar.app.settings

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.adapter.cli.CliAdapterCopy
import com.vibeskoding.familiar.app.adapter.about.PhonePages
import com.vibeskoding.familiar.app.adapter.report.PhoneFacts
import com.vibeskoding.familiar.app.adapter.report.Pictures
import com.vibeskoding.familiar.app.adapter.report.ReportFiles
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.presentation.report.ReportFailure
import com.vibeskoding.familiar.app.presentation.report.ReportFile
import com.vibeskoding.familiar.app.presentation.report.ReportModel
import com.vibeskoding.familiar.app.presentation.report.ReportOutlets
import com.vibeskoding.familiar.app.presentation.report.ReportSources
import com.vibeskoding.familiar.app.presentation.report.knownThings
import com.vibeskoding.familiar.app.ui.report.DraftActions
import com.vibeskoding.familiar.app.ui.report.LeaveActions
import com.vibeskoding.familiar.app.ui.report.PictureActions
import com.vibeskoding.familiar.app.ui.report.ReportActions
import com.vibeskoding.familiar.app.ui.report.ReportScreen
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.redact.ChatLines
import com.vibeskoding.familiar.core.settings.Settings
import com.vibeskoding.familiar.core.update.AppVersion
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the report sheet works with. [scope] lives as long as the process: a save goes on when the sheet closes. */
internal class ReportPorts(
    val model: ReportModel,
    val isOn: Flow<Boolean>,
    val blocksScreenshots: Flow<Boolean>,
    private val files: ReportFiles,
    private val pictures: Pictures,
    private val scope: CoroutineScope,
    /** Where files and pictures are read and written. */
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    fun add(source: Uri) {
        scope.launch {
            val picture = withContext(io) { pictures.load(source) }
            if (picture == null) {
                model.sending.failed(ReportFailure.NotAPicture)
            } else {
                model.pictures.add(picture.asImageBitmap())
            }
        }
    }

    fun save(target: Uri, file: ReportFile) {
        scope.launch {
            val isSaved = withContext(io) { files.write(target, bytesOf(file)) }
            if (isSaved) model.sending.done() else model.sending.failed(ReportFailure.NotSaved)
        }
    }

    private fun bytesOf(file: ReportFile): ByteArray = when (file) {
        is ReportFile.Text -> file.content.encodeToByteArray()
        is ReportFile.Picture -> pictures.png(file.picture.image.asAndroidBitmap(), file.picture.blackout.boxes)
    }
}

internal fun reportPorts(
    services: AppServices,
    problems: Flow<List<Problem>>,
    pages: PhonePages,
    version: AppVersion,
    chat: (() -> Sequence<String>)?,
): ReportPorts {
    val platform = services.platform
    val phone = PhoneFacts(platform.context)
    val files = ReportFiles(platform.context)
    val isOn = platform.settings.observe(Settings.problemReports)
    val sources = ReportSources(
        known = {
            val pasted = ChatLines(chat?.invoke().orEmpty())
            knownThings(platform.computers, services.sessions, phone.deviceNames(), pasted)
        },
        environment = { phone.environment(version) },
        agent = CliAdapterCopy.agentName,
        publicFiles = CliAdapterCopy.publicFiles,
        knowsChat = chat != null,
    )
    val model = ReportModel(problems, isOn, sources, ReportOutlets(pages::browse, files::copy), platform.scope)
    val blocks = platform.settings.observe(Settings.blockScreenshots)
    return ReportPorts(model, isOn, blocks, files, Pictures(platform.context), platform.scope)
}

/** The sheet, opened on the problem of [code] when it has one. It closes when "Problem reports" is turned off. */
@Composable
internal fun Report(ports: ReportPorts, code: ProblemCode?, navigator: Navigator, modifier: Modifier) {
    val model = ports.model
    // Once for each opening: a rotation must not take back what the person picked since.
    var isAimed by rememberSaveable(code) { mutableStateOf(false) }
    LaunchedEffect(code) {
        if (!isAimed && code != null) model.writing.about(code)
        isAimed = true
    }
    val isOn by ports.isOn.collectAsStateWithLifecycle(initialValue = true)
    LaunchedEffect(isOn) { if (!isOn) navigator.back() }
    val ui by remember(model) { model.ui }.collectAsStateWithLifecycle(initialValue = null)
    val blocks by ports.blocksScreenshots.collectAsStateWithLifecycle(initialValue = false)
    val actions = remember(ports, navigator) { actionsOf(ports, navigator) }
    ui?.let { ReportScreen(it, blocks, actions, modifier) }
}

private fun actionsOf(ports: ReportPorts, navigator: Navigator): ReportActions {
    val writing = ports.model.writing
    val pictures = ports.model.pictures
    val sending = ports.model.sending
    return ReportActions(
        back = navigator::back,
        draft = DraftActions(
            pick = writing::pick,
            pickNone = writing::pickNone,
            pickFeature = writing::pickFeature,
            write = writing::write,
            hide = writing::hide,
            hideNothing = writing::hideNothing,
        ),
        pictures = PictureActions(ports::add, pictures::edit, pictures::blackOut, pictures::remove),
        leave = LeaveActions(
            check = writing::check,
            open = sending::open,
            copyReport = sending::copyReport,
            copyLink = sending::copyLink,
            save = ports::save,
            close = sending::forget,
        ),
        screenshotSetting = { navigator.open(Destination.Settings) },
    )
}
