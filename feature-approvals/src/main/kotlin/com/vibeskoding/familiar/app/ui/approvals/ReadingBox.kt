package com.vibeskoding.familiar.app.ui.approvals

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.vibeskoding.familiar.core.design.RowTokens
import com.vibeskoding.familiar.ui.system.component.currentWindowShape
import com.vibeskoding.familiar.ui.system.theme.toComposeDp

/** The most of the window's height that a box takes which has to be read to its end. */
private const val WINDOW_SHARE = 0.6f

/**
 * How high a box of [rows] rows may get. In a low window it is lower, so that Deny and Allow below it stay in view;
 * the rest of the text is reached by scrolling, and none of it is ever left out.
 */
@Composable
internal fun readingBoxHeight(rows: Int): Dp =
    minOf(RowTokens.oneLine.toComposeDp() * rows, currentWindowShape().height.toComposeDp() * WINDOW_SHARE)
