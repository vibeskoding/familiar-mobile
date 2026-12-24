package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.feature.R
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.ConfirmDialog
import com.vibeskoding.familiar.ui.system.component.ConfirmTexts
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.launch

/** The app's own data on this phone, as far as the gate needs to know it. */
interface LocalData {
    /** Whether a newer version of the app wrote the data; this version leaves such data untouched. */
    suspend fun isFromNewerVersion(): Boolean

    /** Deletes everything and makes an empty store; false when that failed and the data is as it was. */
    suspend fun deleteAll(): Boolean
}

/**
 * Shows [content], unless a newer version of the app wrote the [data]: then nothing could be read or kept, so the
 * person chooses between installing that version again and starting empty. [startAgain] begins the app anew, because
 * everything that runs already failed to open the store. The check does not hold back the first frame.
 */
@Composable
fun LocalDataGate(data: LocalData, startAgain: () -> Unit, content: @Composable () -> Unit) {
    var isNewer by rememberSaveable { mutableStateOf(false) }
    var hasFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(data) { isNewer = data.isFromNewerVersion() }
    if (isNewer) {
        NewerDataPage(hasFailed) {
            scope.launch { if (data.deleteAll()) startAgain() else hasFailed = true }
        }
    } else {
        content()
    }
}

@Composable
private fun NewerDataPage(hasFailed: Boolean, onDelete: () -> Unit) {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FamiliarTheme.palette.surface.background.toColor())
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(SpacingTokens.s6.toComposeDp()),
        verticalArrangement = Arrangement.spacedBy(SpacingTokens.s3.toComposeDp(), Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FamiliarText(stringResource(R.string.api_newer_title), Modifier.semantics { heading() }, TextRole.Title)
        FamiliarText(stringResource(R.string.api_newer_body))
        if (hasFailed) {
            val polite = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            FamiliarText(stringResource(R.string.api_newer_failed), polite)
        }
        FamiliarButton(stringResource(R.string.api_newer_delete), { isAsking = true }, weight = ButtonWeight.Danger)
    }
    if (isAsking) {
        val texts = ConfirmTexts(
            title = stringResource(R.string.api_newer_confirm_title),
            body = stringResource(R.string.api_newer_confirm_body),
            confirm = stringResource(R.string.api_newer_delete),
        )
        val confirm = {
            isAsking = false
            onDelete()
        }
        ConfirmDialog(texts, onConfirm = confirm, onCancel = { isAsking = false })
    }
}
