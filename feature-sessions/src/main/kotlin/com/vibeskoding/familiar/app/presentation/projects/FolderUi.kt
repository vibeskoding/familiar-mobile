package com.vibeskoding.familiar.app.presentation.projects

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.project.KnownProject
import com.vibeskoding.familiar.core.project.PathStep

/** What a row of the folder picker is. */
enum class FolderRowKind {
    Folder,
    LinkedFolder,

    /** A folder this account may not read (US-045.3). */
    Locked,

    /** Anything that is no folder; it is shown and cannot be chosen. */
    File,
}

data class FolderRow(val path: String, val name: String, val kind: FolderRowKind) {
    val canOpen: Boolean get() = kind == FolderRowKind.Folder || kind == FolderRowKind.LinkedFolder
}

/** Why a folder cannot be shown. */
enum class FolderProblem { NotFound, NotAFolder, NotAllowed, NoConnection }

/**
 * What the folder picker shows. [folder] is the real path of the open folder, null before the first one is known; it
 * stays when a typed path leads nowhere. [rows] is null while it loads, and [projects] match the typed text.
 */
@Immutable
data class FolderUi(
    val folder: String? = null,
    val steps: List<PathStep> = emptyList(),
    val rows: List<FolderRow>? = null,
    val projects: List<KnownProject> = emptyList(),
    val problem: FolderProblem? = null,
    val query: String = "",
    val showsHidden: Boolean = false,
)
