package com.vibeskoding.familiar.host.session

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.DeletePlan
import com.vibeskoding.familiar.core.session.SessionRow
import com.vibeskoding.familiar.core.session.TrashEntry
import com.vibeskoding.familiar.host.connection.HostLink

/**
 * Looks at the trash of one computer and takes a session out of it again; the agent adapter implements it. Deleting is
 * a [SessionChange]. Only fixed scripts read or write the trash folder (DEC-114).
 */
public interface SessionTrash {
    /** What deleting the session of [row] would move. It changes nothing. */
    public suspend fun plan(link: HostLink, row: SessionRow): Outcome<DeletePlan, ChangeError>

    /** The deleted sessions, the newest first; one that cannot be read is listed too. */
    public suspend fun entries(link: HostLink): Outcome<List<TrashEntry>, ChangeError>

    /** Moves the files of [entry] back. Nothing is overwritten: when anything is in the way, nothing moves. */
    public suspend fun restore(link: HostLink, entry: TrashEntry): Outcome<Unit, ChangeError>
}
