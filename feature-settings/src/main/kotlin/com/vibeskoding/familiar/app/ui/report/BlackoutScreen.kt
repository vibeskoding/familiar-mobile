package com.vibeskoding.familiar.app.ui.report

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.presentation.report.ReportPicture
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.report.Blackout
import com.vibeskoding.familiar.ui.system.component.AppBar
import com.vibeskoding.familiar.ui.system.component.ButtonWeight
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon

/** Boxes over [picture] that are painted into its pixels before it leaves the app (US-213.2). */
@Composable
internal fun BlackoutScreen(picture: ReportPicture, actions: PictureActions, modifier: Modifier = Modifier) {
    var selected by remember(picture.id) { mutableIntStateOf(picture.blackout.boxes.lastIndex) }
    val change = { next: Blackout ->
        if (next != picture.blackout) {
            if (next.boxes.size != picture.blackout.boxes.size) selected = next.boxes.lastIndex
            actions.blackOut(picture.id, next)
        }
    }
    BackHandler { actions.edit(null) }
    Column(modifier.fillMaxSize()) {
        AppBar(picture.fileName, onBack = { actions.edit(null) })
        Remark(stringResource(R.string.settings_report_blackout_help))
        BlackoutCanvas(picture, Selection(selected) { selected = it }, change, Modifier.weight(1f))
        Buttons {
            val blackout = picture.blackout
            FamiliarButton(
                stringResource(R.string.settings_report_add_box),
                { change(blackout.addCentred()) },
                icon = FamiliarIcon.Add,
            )
            FamiliarButton(
                stringResource(R.string.settings_report_remove_box),
                { change(blackout.remove(selected)) },
                enabled = selected in blackout.boxes.indices,
                icon = FamiliarIcon.Delete,
            )
            FamiliarButton(
                stringResource(R.string.settings_report_undo),
                { change(blackout.undo()) },
                enabled = blackout.canUndo,
                icon = FamiliarIcon.Undo,
            )
            FamiliarButton(stringResource(R.string.settings_report_remove), { actions.remove(picture.id) })
            FamiliarButton(
                stringResource(R.string.settings_report_done),
                { actions.edit(null) },
                weight = ButtonWeight.Primary,
            )
        }
    }
}
