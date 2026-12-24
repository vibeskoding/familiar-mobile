package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.design.Argb
import com.vibeskoding.familiar.ui.system.component.StatusMark
import com.vibeskoding.familiar.ui.system.component.StatusShape
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

/** The mark of a session that works (US-195.6), at the start of its turn. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StatusMarkTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theRingIsBrightForThreeQuartersAndDimForTheLast() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FamiliarTheme {
                Box(Modifier.testTag("mark").background(Color.White)) {
                    StatusMark(StatusShape.TurningArc, Argb(0xFF000000))
                }
            }
        }
        val pixels = compose.onNodeWithTag("mark").captureToImage().toPixelMap()
        // The line runs at 0.34 of the width around the middle; a corner of the square lies at 45 degrees.
        val offset = (pixels.width * 0.34 * 0.707).toInt()
        val middle = pixels.width / 2
        fun light(x: Int, y: Int) = pixels[middle + x * offset, middle + y * offset].red
        val bright = listOf(light(1, 1), light(-1, 1), light(-1, -1))
        assertTrue(bright.all { it < 0.2f }, "bright: $bright")
        assertTrue(light(1, -1) in 0.5f..0.9f, "dim: ${light(1, -1)}")
    }
}
