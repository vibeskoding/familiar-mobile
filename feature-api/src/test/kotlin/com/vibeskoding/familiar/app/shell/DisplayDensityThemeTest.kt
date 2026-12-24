package com.vibeskoding.familiar.app.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.core.design.DensityDp
import com.vibeskoding.familiar.core.design.DisplayDensity
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class DisplayDensityThemeTest {
    @get:Rule
    val compose = createComposeRule()

    private val length = DensityDp.of(compact = 36, normal = 44)

    @Test
    fun aLengthFollowsTheDensityOfTheThemeWhileItIsOnTheScreen() {
        var density by mutableStateOf(DisplayDensity.Compact)
        compose.setContent {
            FamiliarTheme(density = density) { Box(Modifier.testTag("box").size(length.toComposeDp())) }
        }
        compose.onNodeWithTag("box").assertHeightIsEqualTo(36.dp)
        density = DisplayDensity.Normal
        compose.onNodeWithTag("box").assertHeightIsEqualTo(44.dp)
    }

    @Test
    fun theThemeIsNormalWhenNobodyChose() {
        compose.setContent { FamiliarTheme { Box(Modifier.testTag("box").size(length.toComposeDp())) } }
        compose.onNodeWithTag("box").assertHeightIsEqualTo(44.dp)
    }
}
