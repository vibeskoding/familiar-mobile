package com.vibeskoding.familiar.app.sessions

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vibeskoding.familiar.app.adapter.clipboard.Clipboard
import com.vibeskoding.familiar.app.feature.Destination
import com.vibeskoding.familiar.app.feature.Feature
import com.vibeskoding.familiar.app.feature.Navigator
import com.vibeskoding.familiar.app.feature.PendingFeature
import com.vibeskoding.familiar.app.presentation.sessions.SessionListModel
import com.vibeskoding.familiar.app.presentation.sessions.SessionOrganiser
import com.vibeskoding.familiar.core.project.ProjectRef
import kotlinx.coroutines.CoroutineDispatcher

/** What the screens of this feature work with; read on first use, never while the app is wired. */
internal class SessionsParts(
    val list: SessionListModel,
    val compute: CoroutineDispatcher,
    val organiser: SessionOrganiser,
    val projects: ProjectParts,
    val clipboard: Clipboard,
    val onRefresh: () -> Unit,
)

/** The screens of the sessions feature; the ones that are not built yet say so. */
internal class SessionsFeature(parts: () -> SessionsParts) : Feature {
    private val parts by lazy(parts)
    private val pending = PendingFeature(setOf(Destination.Search::class))

    override fun owns(destination: Destination): Boolean =
        destination == Destination.Sessions || destination == Destination.NewSession ||
            destination is Destination.Project || pending.owns(destination)

    @Composable
    override fun Content(destination: Destination, navigator: Navigator, modifier: Modifier) {
        if (destination == Destination.Sessions) {
            SessionListPlace(parts, navigator, project = null, modifier)
        } else if (destination is Destination.Project) {
            val project = ProjectRef(destination.computerId, destination.folder)
            SessionListPlace(parts, navigator, project, modifier)
        } else if (destination == Destination.NewSession) {
            NewSessionPlace(parts.projects, navigator, modifier)
        } else {
            pending.Content(destination, navigator, modifier)
        }
    }
}
