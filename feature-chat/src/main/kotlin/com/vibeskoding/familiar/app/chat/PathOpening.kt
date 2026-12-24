package com.vibeskoding.familiar.app.chat

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vibeskoding.familiar.app.data.chat.PathAnswer
import com.vibeskoding.familiar.app.data.chat.PathChecks
import com.vibeskoding.familiar.app.feature.AppServices
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.core.render.PathKind
import com.vibeskoding.familiar.core.render.oneLineText
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.session.SessionRef
import com.vibeskoding.familiar.ui.system.render.PathLinks
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The paths of the chat of [session] in [folder]: which are on the computer, and where a tap on one leads. */
@Composable
internal fun rememberPathLinks(
    services: AppServices,
    session: SessionRef,
    navigator: Navigator,
    folder: String?,
): PathLinks {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val project by rememberUpdatedState(folder)
    val paths = remember(session, scope) {
        PathChecks({ services.connections.link(session.computerId).getOrNull()?.files }, { project }, scope)
    }
    val name = remember(session) {
        services.platform.computers.computers().map { all ->
            all.getOrNull()?.find { it.id == session.computerId }?.label
        }
    }.collectAsStateWithLifecycle(null)
    val found by paths.found.collectAsStateWithLifecycle()
    val look: (String, (PathAnswer.There) -> Destination) -> Unit = remember(paths, navigator, context) {
        { written, leadsTo ->
            scope.launch {
                when (val answer = paths.look(written)) {
                    is PathAnswer.There -> navigator.open(leadsTo(answer))
                    PathAnswer.Gone -> context.tell(R.string.chat_path_gone, name.value)
                    PathAnswer.Unreachable -> context.tell(R.string.chat_path_unreachable, name.value)
                }
            }
        }
    }
    return remember(found, paths, look) {
        PathLinks(
            found = found,
            onCheck = paths::check,
            onOpen = { written -> look(written) { placeOf(session, it) } },
            onShowInFolder = { written ->
                look(written) { Destination.Files(session, it.path.substringBeforeLast('/').ifEmpty { "/" }) }
            },
        )
    }
}

private fun placeOf(session: SessionRef, there: PathAnswer.There): Destination = when (there.kind) {
    PathKind.File -> Destination.FileView(session, there.path, there.line)
    PathKind.Folder -> Destination.Files(session, there.path)
}

private fun Context.tell(message: Int, computer: String?) {
    Toast.makeText(this, getString(message, oneLineText(computer.orEmpty())), Toast.LENGTH_SHORT).show()
}
