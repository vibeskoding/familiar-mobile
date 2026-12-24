package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import com.vibeskoding.familiar.app.files.R
import com.vibeskoding.familiar.app.presentation.files.FileEvent
import com.vibeskoding.familiar.app.presentation.files.PictureView
import com.vibeskoding.familiar.app.presentation.files.ViewMode
import com.vibeskoding.familiar.core.document.PictureProblem
import com.vibeskoding.familiar.core.document.PixelSize
import com.vibeskoding.familiar.ui.system.component.FamiliarButton
import com.vibeskoding.familiar.ui.system.component.FamiliarText

/** A picture fitted to the space there is, or why there is none (US-063). The space decides how large it is decoded. */
@Composable
internal fun PictureContent(
    view: PictureView,
    onEvent: (FileEvent) -> Unit,
    draw: @Composable (PictureView.Shown) -> Unit,
    modifier: Modifier = Modifier,
) {
    val measured = modifier.fillMaxWidth().onSizeChanged { space ->
        if (space.width > 0 && space.height > 0) onEvent(FileEvent.Fit(PixelSize(space.width, space.height)))
    }
    Box(measured, contentAlignment = Alignment.Center) {
        when (view) {
            PictureView.Loading -> FamiliarText(stringResource(R.string.files_loading))

            is PictureView.Shown -> draw(view)

            is PictureView.Failed -> Centred {
                FamiliarText(stringResource(problemOf(view.problem)))
                FamiliarButton(stringResource(R.string.files_show_bytes), { onEvent(FileEvent.Show(ViewMode.Bytes)) })
            }
        }
    }
}

private fun problemOf(problem: PictureProblem): Int = when (problem) {
    PictureProblem.TooLarge -> R.string.files_picture_too_large
    PictureProblem.Broken -> R.string.files_picture_broken
    PictureProblem.Unsupported -> R.string.files_picture_unsupported
    PictureProblem.TookTooLong -> R.string.files_picture_slow
}
