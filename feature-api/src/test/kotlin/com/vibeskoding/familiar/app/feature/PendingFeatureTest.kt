package com.vibeskoding.familiar.app.feature

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Also the pattern for a Compose screen test on the JVM: no emulator, one state per test. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class PendingFeatureTest {
    @get:Rule
    val compose = createComposeRule()

    private val feature = PendingFeature(setOf(Destination.Settings::class))

    private val nowhere = object : Navigator {
        override fun open(destination: Destination) = Unit

        override fun back() = Unit
    }

    @Test
    fun saysThatTheScreenIsNotBuilt() {
        compose.setContent { feature.Content(Destination.Settings, nowhere, Modifier) }
        compose.onNodeWithText("Not built yet").assertIsDisplayed()
    }

    @Test
    fun ownsOnlyItsDestinations() {
        assertTrue(feature.owns(Destination.Settings))
        assertFalse(feature.owns(Destination.About))
    }
}
