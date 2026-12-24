package com.vibeskoding.familiar.app.presentation.sessions

import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.session.SessionEntry
import com.vibeskoding.familiar.host.session.ScratchFiles
import com.vibeskoding.familiar.host.session.SessionRemovals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.launch

/** The question before a dismiss that erases [files] of the scratch folder of [session] for good. */
data class DismissQuestion(val session: SessionEntry, val files: Int)

/**
 * Takes a session off the background list. The command erases the folder of the job with it, so the files in its
 * scratch folder are counted first; when there are any, nothing happens before the person agreed.
 */
internal class SessionDismissing(
    private val scratch: ScratchFiles,
    private val removals: SessionRemovals,
    private val tell: suspend (ListNews) -> Unit,
    private val scope: CoroutineScope,
) {
    private val asked = MutableStateFlow<DismissQuestion?>(null)

    val question: StateFlow<DismissQuestion?> = asked.asStateFlow()

    fun dismiss(session: SessionEntry) {
        scope.launch {
            when (val found = scratch.count(session)) {
                is Outcome.Failure -> tell(ListNews.Failed(problemOf(found.error)))

                is Outcome.Success -> if (found.value == 0) {
                    removals.remove(session)
                } else {
                    asked.value = DismissQuestion(session, found.value)
                }
            }
        }
    }

    fun confirm() {
        val question = asked.getAndUpdate { null } ?: return
        removals.remove(question.session, question.files)
    }

    fun drop() {
        asked.value = null
    }
}
