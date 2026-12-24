package com.vibeskoding.familiar.app.shell

import android.content.Context
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vibeskoding.familiar.app.feature.AppShortcut
import com.vibeskoding.familiar.app.feature.Shortcuts
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class SystemShortcutsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val shortcuts = Shortcuts()

    private fun published() = shortcuts.forSystemHelper(context).associate { group ->
        group.label.toString() to group.items.map { Triple(it.label.toString(), it.keycode, it.modifiers) }
    }

    @Test
    fun theSystemListShowsWhatIsBoundWithItsKeys() {
        listOf(AppShortcut.Files, AppShortcut.NewSession, AppShortcut.Sidebar).forEach { shortcuts.add(it) {} }
        val ctrl = KeyEvent.META_CTRL_ON
        val go = listOf(
            Triple("New session", KeyEvent.KEYCODE_N, ctrl),
            Triple("Show or fold the sidebar", KeyEvent.KEYCODE_B, ctrl),
        )
        val files = Triple("Show or hide the files", KeyEvent.KEYCODE_E, ctrl or KeyEvent.META_SHIFT_ON)
        assertEquals(mapOf("Go to" to go, "Session" to listOf(files)), published())
    }

    @Test
    fun aShortcutThatDoesNothingIsNotPublished() {
        assertEquals(emptyMap(), published())
        val action = {}
        shortcuts.add(AppShortcut.Save, action)
        shortcuts.remove(AppShortcut.Save, action)
        assertEquals(emptyMap(), published())
    }
}
