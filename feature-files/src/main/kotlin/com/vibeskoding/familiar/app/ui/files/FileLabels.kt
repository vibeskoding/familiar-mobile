package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.core.design.IconTokens
import com.vibeskoding.familiar.core.design.relativeLuminance
import com.vibeskoding.familiar.core.files.FolderProblem
import com.vibeskoding.familiar.core.files.GitColours
import com.vibeskoding.familiar.core.files.GitMark
import com.vibeskoding.familiar.core.files.SizeUnit
import com.vibeskoding.familiar.core.files.TreeRow
import com.vibeskoding.familiar.core.files.shownSize
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.ui.system.icons.FileIconAsset
import com.vibeskoding.familiar.ui.system.icons.FileIcons
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date

private const val TENTHS = 10.0
private const val DARK_BELOW = 0.5

/** The git colours for the theme in use. */
internal val gitColours: GitColours
    @Composable
    @ReadOnlyComposable
    get() = if (relativeLuminance(FamiliarTheme.palette.surface.background) < DARK_BELOW) {
        GitColours.Dark
    } else {
        GitColours.Light
    }

/** The Material Icon Theme picture of a file or folder. It repeats the name, so a screen reader skips it. */
@Composable
internal fun NodeIcon(row: TreeRow.Node, modifier: Modifier = Modifier) {
    val asset = when {
        row.isFolder && row.expanded -> FileIconAsset.FolderOpen
        row.isFolder -> FileIconAsset.Folder
        else -> FileIcons.forFile(row.node.name)
    }
    Image(painterResource(asset.resId), contentDescription = null, modifier.size(IconTokens.row.toComposeDp()))
}

@Composable
internal fun sizeText(bytes: Long): String {
    val size = shownSize(bytes)
    val number = NumberFormat.getInstance().apply { maximumFractionDigits = 1 }.format(size.tenths / TENTHS)
    val unit = when (size.unit) {
        SizeUnit.Bytes -> R.string.files_size_bytes
        SizeUnit.KiB -> R.string.files_size_kib
        SizeUnit.MiB -> R.string.files_size_mib
        SizeUnit.GiB -> R.string.files_size_gib
        SizeUnit.TiB -> R.string.files_size_tib
    }
    return stringResource(unit, number)
}

/** A moment in the time zone and format of the phone. */
internal fun timeText(atMillis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(atMillis))

@Composable
internal fun problemText(problem: FolderProblem): String = stringResource(
    when (problem) {
        FolderProblem.NotAllowed -> R.string.files_problem_not_allowed
        FolderProblem.NotFound -> R.string.files_problem_not_found
        FolderProblem.NotConnected -> R.string.files_problem_not_connected
        FolderProblem.Failed -> R.string.files_problem_failed
    },
)

@Composable
private fun markText(mark: GitMark): String = stringResource(
    when (mark) {
        GitMark.Conflict -> R.string.files_git_conflict
        GitMark.Deleted -> R.string.files_git_deleted
        GitMark.Modified -> R.string.files_git_modified
        GitMark.Added -> R.string.files_git_added
        GitMark.Renamed -> R.string.files_git_renamed
        GitMark.Untracked -> R.string.files_git_untracked
        GitMark.Ignored -> R.string.files_git_ignored
    },
)

/** What a screen reader says for [row]: name, kind, git state, and whether a folder is open. */
@Composable
internal fun spokenText(row: TreeRow.Node): String {
    val kind = when {
        row.isFolder -> R.string.files_kind_folder
        row.locked -> R.string.files_kind_protected
        else -> R.string.files_kind_file
    }
    val inside = stringResource(R.string.files_git_inside).takeIf { row.mark == null && row.inside != null }
    val open = if (row.expanded) R.string.files_expanded else R.string.files_collapsed
    return listOfNotNull(
        visibleText(row.node.name),
        stringResource(kind),
        row.mark?.let { markText(it) } ?: inside,
        if (row.isFolder) stringResource(open) else null,
    ).joinToString()
}
