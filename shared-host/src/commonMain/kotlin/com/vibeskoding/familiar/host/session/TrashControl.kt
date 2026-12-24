package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.DeletePlan
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.core.session.TrashEntry
import com.vibeskoding.familiar.host.connection.HostConnections
import com.vibeskoding.familiar.host.connection.HostLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async

/** The trash of every computer: what a delete would move there, what is there, and the way back. */
public interface TrashControl {
    public suspend fun plan(session: SessionEntry): Outcome<DeletePlan, ChangeError>

    public suspend fun entries(computerId: Long): Outcome<List<TrashEntry>, ChangeError>

    /** Moves [entry] back. It goes on when its screen is left. */
    public suspend fun restore(computerId: Long, entry: TrashEntry): Outcome<Unit, ChangeError>
}

/** [onChanged] reads the lists again after something came back. */
public class LiveTrashControl(
    private val connections: HostConnections,
    private val trash: SessionTrash,
    private val onChanged: () -> Unit,
    private val scope: CoroutineScope,
) : TrashControl {
    override suspend fun plan(session: SessionEntry): Outcome<DeletePlan, ChangeError> =
        onLink(session.ref.computerId) { trash.plan(it, session.row) }

    override suspend fun entries(computerId: Long): Outcome<List<TrashEntry>, ChangeError> =
        onLink(computerId) { trash.entries(it) }

    override suspend fun restore(computerId: Long, entry: TrashEntry): Outcome<Unit, ChangeError> =
        scope.async { onLink(computerId) { trash.restore(it, entry).also { onChanged() } } }.await()

    private suspend fun <T> onLink(
        computerId: Long,
        use: suspend (HostLink) -> Outcome<T, ChangeError>,
    ): Outcome<T, ChangeError> = when (val link = connections.link(computerId)) {
        is Outcome.Failure -> Outcome.Failure(ChangeError.Host(link.error))
        is Outcome.Success -> use(link.value)
    }
}
