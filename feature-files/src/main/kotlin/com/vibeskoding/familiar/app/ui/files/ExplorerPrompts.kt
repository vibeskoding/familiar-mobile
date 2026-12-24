package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.app.presentation.files.ExplorerEvent
import com.vibeskoding.familiar.app.presentation.files.ExplorerPrompt
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.files.FileNode
import com.vibeskoding.familiar.core.files.NodeKind
import com.vibeskoding.familiar.core.files.visibleText
import com.vibeskoding.familiar.core.format.formatBytes
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.ContentSheet
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlin.time.Duration.Companion.seconds

/** The question, answer or details over the tree. */
@Composable
internal fun ExplorerPromptView(prompt: ExplorerPrompt, onEvent: (ExplorerEvent) -> Unit) {
    val dismiss = { onEvent(ExplorerEvent.Dismiss) }
    when (prompt) {
        is ExplorerPrompt.LeavesProject -> ConfirmDialog(
            texts = ConfirmTexts(
                title = stringResource(R.string.files_outside_title),
                body = stringResource(R.string.files_outside_body, visibleText(prompt.target)),
                confirm = stringResource(R.string.files_open),
            ),
            onConfirm = { onEvent(ExplorerEvent.Follow(prompt)) },
            onCancel = dismiss,
            weight = ButtonWeight.Primary,
        )

        is ExplorerPrompt.Details -> FactSheet(visibleText(prompt.node.name), nodeFacts(prompt.node), dismiss)

        is ExplorerPrompt.Branch -> FactSheet(stringResource(R.string.files_branch), branchFacts(prompt), dismiss)

        ExplorerPrompt.Protected -> ContentSheet(stringResource(R.string.files_protected_title), dismiss) {
            SheetText(stringResource(R.string.files_protected))
        }

        is ExplorerPrompt.CannotOpen -> ContentSheet(visibleText(prompt.node.name), dismiss) {
            SheetText(problemText(prompt.problem))
        }
    }
}

@Composable
internal fun SheetText(text: String) = FamiliarText(text, Modifier.padding(SpacingTokens.padding.toComposeDp()))

/** Name and value pairs that a person can select and copy. */
@Composable
internal fun FactSheet(title: String, facts: List<Pair<String, String>>, onDismiss: () -> Unit) {
    ContentSheet(title, onDismiss) {
        SelectionContainer {
            Column(Modifier.padding(horizontal = SpacingTokens.padding.toComposeDp())) {
                facts.forEach { (name, value) ->
                    val muted = FamiliarTheme.palette.surface.foregroundMuted
                    FamiliarText(name, role = TextRole.Meta, colour = muted)
                    FamiliarText(value, Modifier.padding(bottom = SpacingTokens.block.toComposeDp()))
                }
            }
        }
    }
}

@Composable
internal fun nodeFacts(node: FileNode): List<Pair<String, String>> {
    val kind = when (node.kind) {
        NodeKind.File -> R.string.files_kind_file
        NodeKind.Folder -> R.string.files_kind_folder
        NodeKind.Link -> R.string.files_kind_link
        NodeKind.Special -> R.string.files_kind_special
    }
    return listOf(
        stringResource(R.string.files_fact_kind) to stringResource(kind),
        stringResource(R.string.files_fact_size) to formatBytes(node.size),
        stringResource(R.string.files_fact_modified) to timeText(node.modifiedAtMillis),
        stringResource(R.string.files_fact_path) to visibleText(node.path),
    )
}

@Composable
private fun branchFacts(prompt: ExplorerPrompt.Branch): List<Pair<String, String>> {
    val none = stringResource(R.string.files_branch_none)
    val commit = prompt.commit
    return listOfNotNull(
        stringResource(R.string.files_branch) to
            visibleText(prompt.branch.name ?: stringResource(R.string.files_branch_detached)),
        stringResource(R.string.files_branch_upstream) to visibleText(prompt.branch.upstream ?: none),
        commit?.let { stringResource(R.string.files_branch_commit) to visibleText(it.subject) },
        commit?.let {
            stringResource(R.string.files_branch_time) to timeText(it.atSeconds.seconds.inWholeMilliseconds)
        },
    )
}
