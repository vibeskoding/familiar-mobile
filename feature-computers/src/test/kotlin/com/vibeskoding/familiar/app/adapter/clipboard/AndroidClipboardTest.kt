package com.vibeskoding.familiar.app.adapter.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** US-003.5: a copy is marked as sensitive, and only the very text that was copied counts as still there. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class AndroidClipboardTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = context.getSystemService(ClipboardManager::class.java)
    private val clipboard = AndroidClipboard({ "key" }) { context }

    @Test
    fun aCopyIsSensitiveAndIsKnownAgain() {
        clipboard.put("key line")
        val description = checkNotNull(manager.primaryClipDescription)
        assertTrue(description.extras.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
        assertEquals(true, clipboard.holds("key line"))
        assertEquals(false, clipboard.holds("another"))
        manager.setPrimaryClip(ClipData.newPlainText(null, "their own"))
        assertEquals(false, clipboard.holds("key line"))
    }

    @Test
    fun aClearedClipboardCannotBeReadAsHoldingAnything() {
        clipboard.put("key line")
        clipboard.clear()
        assertEquals(null, clipboard.holds("key line"))
    }
}
