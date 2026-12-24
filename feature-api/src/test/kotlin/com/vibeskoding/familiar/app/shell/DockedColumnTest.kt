package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.design.Dp
import com.vibeskoding.familiar.core.layout.Fold
import com.vibeskoding.familiar.core.layout.FoldAxis
import com.vibeskoding.familiar.core.layout.Span
import com.vibeskoding.familiar.ui.system.component.DockedColumn
import com.vibeskoding.familiar.ui.system.component.LocalFold
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w800dp-h800dp-mdpi")
class DockedColumnTest {
    @get:Rule
    val compose = createComposeRule()

    private var fold: Fold? by mutableStateOf(null)

    private fun show() = compose.setContent {
        CompositionLocalProvider(LocalFold provides fold) {
            DockedColumn(dock = { Box(Modifier.fillMaxWidth().height(100.dp).testTag("dock")) }) {
                Box(Modifier.fillMaxSize().testTag("content"))
            }
        }
    }

    @Test
    fun withoutAFoldTheDockIsAsHighAsItWantsAndEndsTheColumn() {
        show()
        compose.onNodeWithTag("content").assertHeightIsEqualTo(700.dp)
        compose.onNodeWithTag("dock").assertTopPositionInRootIsEqualTo(700.dp)
        fold = Fold(FoldAxis.Vertical, Span(Dp.of(390), Dp.of(410)))
        compose.onNodeWithTag("content").assertHeightIsEqualTo(700.dp)
    }

    @Test
    fun onATableTheContentEndsAtTheHingeAndTheDockBeginsBelowTheGap() {
        fold = Fold(FoldAxis.Horizontal, Span(Dp.of(390), Dp.of(410)))
        show()
        compose.onNodeWithTag("content").assertHeightIsEqualTo(390.dp)
        compose.onNodeWithTag("dock").assertTopPositionInRootIsEqualTo(434.dp)
    }

    @Test
    fun aFoldThatLeavesNoRoomBelowKeepsBothAboveIt() {
        fold = Fold(FoldAxis.Horizontal, Span(Dp.of(680), Dp.of(690)))
        show()
        compose.onNodeWithTag("content").assertHeightIsEqualTo(580.dp)
        compose.onNodeWithTag("dock").assertTopPositionInRootIsEqualTo(580.dp)
    }
}
