package com.vibeskoding.familiar.app.presentation.files

import com.vibeskoding.familiar.core.files.FileNode

/** A copy above this size needs a yes first, because it takes long and may cost mobile data (US-068.2). */
internal const val LARGE_COPY_BYTES: Long = 100L * 1024 * 1024

internal val FileNode.isLargeCopy: Boolean get() = size > LARGE_COPY_BYTES

/** Why a copy failed. */
enum class CopyProblem { Changed, Unread, Unwritten }

/** Where a copy to the phone stands. */
sealed interface CopyState {
    data object None : CopyState

    data class Running(val writtenBytes: Long, val totalBytes: Long) : CopyState

    data object Done : CopyState

    data class Failed(val problem: CopyProblem) : CopyState
}
