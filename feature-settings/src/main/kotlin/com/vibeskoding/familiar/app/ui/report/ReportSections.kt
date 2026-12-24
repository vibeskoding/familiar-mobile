package com.vibeskoding.familiar.app.ui.report

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.app.presentation.report.ReportUi
import com.vibeskoding.familiar.app.settings.R
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ReportFeature
import com.vibeskoding.familiar.core.report.cause
import com.vibeskoding.familiar.core.report.effect
import com.vibeskoding.familiar.core.report.label
import com.vibeskoding.familiar.ui.system.component.ActionRow
import com.vibeskoding.familiar.ui.system.component.FamiliarIconImage
import com.vibeskoding.familiar.ui.system.component.FieldTexts
import com.vibeskoding.familiar.ui.system.component.LabelledArea
import com.vibeskoding.familiar.ui.system.component.PickerItem
import com.vibeskoding.familiar.ui.system.component.PickerSheet
import com.vibeskoding.familiar.ui.system.component.RowTexts
import com.vibeskoding.familiar.ui.system.icons.FamiliarIcon

/** That issues are public and that the app sends nothing (SC-81). */
internal fun LazyListScope.introduction() {
    item(key = "public") { Paragraph(stringResource(R.string.settings_report_public)) }
    item(key = "nothing sent") { Paragraph(stringResource(R.string.settings_report_unsent)) }
}

/** What was recorded, newest first, "None of these", and then what else the report is about. */
internal fun LazyListScope.problems(ui: ReportUi, actions: DraftActions) {
    header(R.string.settings_report_problem)
    // Two entries of the record never agree in code, state and error.
    itemsIndexed(ui.problems, key = { _, one -> "${one.code} ${one.state} ${one.error}" }) { _, problem ->
        Choice(problemTexts(problem), isChosen = problem == ui.picked) { actions.pick(problem) }
    }
    item(key = "none") {
        val title = stringResource(R.string.settings_report_none)
        Choice(RowTexts(title), isChosen = ui.picked == null, actions.pickNone)
    }
    if (ui.picked == null) item(key = "feature") { FeatureRow(ui, actions.pickFeature) }
}

@Composable
private fun problemTexts(problem: Problem): RowTexts {
    val what = "${problem.cause} → ${problem.effect}"
    return RowTexts(what, whenAndHowOften(problem))
}

/** A row of a choice of one, marked once with a check. */
@Composable
private fun Choice(texts: RowTexts, isChosen: Boolean, onClick: () -> Unit) {
    ActionRow(texts, onClick, Modifier.semantics { selected = isChosen }) {
        if (isChosen) FamiliarIconImage(FamiliarIcon.Check, stringResource(R.string.settings_report_chosen))
    }
}

@Composable
private fun FeatureRow(ui: ReportUi, onPick: (ReportFeature) -> Unit) {
    var isPicking by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.settings_report_feature)
    ActionRow(RowTexts(title, ui.feature.label(ui.agent), FamiliarIcon.Category), { isPicking = true })
    if (isPicking) {
        PickerSheet(
            title = title,
            items = ReportFeature.entries.map { PickerItem(it.key, it.label(ui.agent)) },
            onPick = { key ->
                ReportFeature.entries.firstOrNull { it.key == key }?.let(onPick)
                isPicking = false
            },
            onDismiss = { isPicking = false },
            selected = ui.feature.key,
        )
    }
}

/** The person's own words; the field keeps them and tells every change. */
internal fun LazyListScope.note(ui: ReportUi, actions: DraftActions) {
    item(key = "note") {
        // Not the saveable state of a text field: that writes what the person typed into the saved state of the app.
        val state = remember { TextFieldState(ui.note) }
        val write by rememberUpdatedState(actions.write)
        LaunchedEffect(state) { snapshotFlow { state.text.toString() }.collect { write(it) } }
        val texts = FieldTexts(
            stringResource(R.string.settings_report_note),
            stringResource(R.string.settings_report_note_hint),
        )
        LabelledArea(state, texts, Modifier.inset())
    }
}
