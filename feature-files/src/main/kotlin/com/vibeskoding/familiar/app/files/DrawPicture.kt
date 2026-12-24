package com.vibeskoding.familiar.app.files

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import com.vibeskoding.familiar.app.adapter.files.BitmapPicture
import com.vibeskoding.familiar.core.document.Picture

/** Draws [picture] as large as it fits, in its shape; [label] is what a screen reader says. */
@Composable
internal fun DrawPicture(picture: Picture, label: String, modifier: Modifier = Modifier) {
    val bitmap = (picture as? BitmapPicture)?.bitmap ?: return
    Image(remember(bitmap) { bitmap.asImageBitmap() }, contentDescription = label, modifier = modifier)
}
