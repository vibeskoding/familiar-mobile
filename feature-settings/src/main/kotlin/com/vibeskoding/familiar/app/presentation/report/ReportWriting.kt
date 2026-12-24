package com.vibeskoding.familiar.app.presentation.report

import androidx.compose.ui.graphics.ImageBitmap
import com.vibeskoding.familiar.core.report.Blackout
import com.vibeskoding.familiar.core.report.IssueReport
import com.vibeskoding.familiar.core.report.Problem
import com.vibeskoding.familiar.core.report.ProblemCode
import com.vibeskoding.familiar.core.report.ReportFeature

/** What the person chooses and writes. */
class ReportWriting internal constructor(private val store: DraftStore) {
    /** The sheet was opened from the row of an error with [code]. */
    fun about(code: ProblemCode) = store.change { it.copy(pick = Pick.OfCode(code), sent = null) }

    fun pick(problem: Problem) = store.change { it.copy(pick = Pick.This(problem)) }

    fun pickNone() = store.change { it.copy(pick = Pick.None) }

    fun pickFeature(feature: ReportFeature) = store.change { it.copy(feature = feature) }

    fun write(note: String) {
        if (note != store.draft.value.note) store.change { it.copy(note = note) }
    }

    fun hide(text: String) {
        val chosen = text.trim()
        if (chosen.isNotEmpty()) store.change { it.copy(hides = (it.hides - chosen) + chosen) }
    }

    fun hideNothing() = store.change { it.copy(hides = emptyList()) }

    /** The person looked at [shown] and the pictures; any later change takes this back. */
    fun check(shown: IssueReport, isChecked: Boolean) {
        store.keep { it.copy(checked = shown.words.takeIf { _ -> isChecked }) }
    }
}

/** The pictures of the report and the one that is being blacked out. */
class ReportPictures internal constructor(private val store: DraftStore) {
    fun add(image: ImageBitmap) = store.change {
        val id = it.picturesAdded + 1
        val picture = ReportPicture(id, image, Blackout(image.width, image.height))
        it.copy(pictures = it.pictures + picture, picturesAdded = id, editing = id)
    }

    /** Every new picture opens in the blackout editor; null closes it. */
    fun edit(id: Int?) = store.keep { it.copy(editing = id) }

    fun blackOut(id: Int, blackout: Blackout) = store.change { draft ->
        draft.copy(pictures = draft.pictures.map { if (it.id == id) it.copy(blackout = blackout) else it })
    }

    fun remove(id: Int) = store.change { draft ->
        draft.copy(
            pictures = draft.pictures.filterNot { it.id == id },
            editing = draft.editing.takeUnless { it == id },
        )
    }
}
