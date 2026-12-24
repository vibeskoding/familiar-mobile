package com.vibeskoding.familiar.app.ui.files

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.vibeskoding.familiar.app.presentation.files.FileEvent
import com.vibeskoding.familiar.app.presentation.files.FileState
import com.vibeskoding.familiar.app.presentation.files.HEX_PAGE_BYTES
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.core.document.HexRow
import com.vibeskoding.familiar.core.format.formatBytes
import com.vibeskoding.familiar.ui.system.component.FamiliarText
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** Tag of the scrolling bytes, for tests. */
internal const val HEX_TAG = "files-hex"

/** A window at least this wide fits 16 bytes in a row; a narrower one gets 8. */
private val WIDE: Dp = Dp.of(600)
private const val WIDE_ROW = 16
private const val NARROW_ROW = 8

/** The bytes of a file, read page by page as they come into view (US-064). */
@Composable
internal fun HexView(state: FileState, onEvent: (FileEvent) -> Unit, modifier: Modifier = Modifier) {
    val size = state.node?.size ?: return
    Column(modifier.fillMaxWidth()) {
        StatusLine(listOfNotNull(state.detected?.format?.title?.ifEmpty { null }, formatBytes(size)).joinToString())
        BoxWithConstraints {
            val width = if (maxWidth >= WIDE.toComposeDp()) WIDE_ROW else NARROW_ROW
            // A lazy list counts its rows in an Int: past 16 GiB the last bytes are out of reach.
            val rows = ((size + width - 1) / width).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            LazyColumn(Modifier.fillMaxSize().testTag(HEX_TAG), state = rememberLazyListState()) {
                items(rows) { row -> ByteRow(row.toLong() * width, width, state.pages, onEvent) }
            }
        }
    }
}

@Composable
private fun ByteRow(offset: Long, width: Int, pages: Map<Long, ByteArray>, onEvent: (FileEvent) -> Unit) {
    val number = offset / HEX_PAGE_BYTES
    val page = pages[number]
    if (page == null) LaunchedEffect(number) { onEvent(FileEvent.NeedPage(number)) }
    val row = HexRow.of(page ?: ByteArray(0), (offset % HEX_PAGE_BYTES).toInt(), width)
    FamiliarText(
        text = "${HexRow.offsetText(offset)}  ${row.hex}  ${row.text}",
        modifier = Modifier.padding(horizontal = SpacingTokens.linePad.toComposeDp()),
        role = TextRole.Code,
        maxLines = 1,
    )
}
