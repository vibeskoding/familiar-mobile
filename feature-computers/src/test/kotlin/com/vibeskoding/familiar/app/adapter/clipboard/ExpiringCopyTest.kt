package com.vibeskoding.familiar.app.adapter.clipboard

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

/** US-003.5: the copy goes after 60 s, and only when the clipboard still holds it. */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpiringCopyTest {
    private class Board : PhoneClipboard {
        var text: String? = null
        var isHidden = false

        override fun put(text: String) {
            this.text = text
        }

        override fun holds(text: String): Boolean? = if (isHidden) null else this.text == text

        override fun clear() {
            text = null
        }
    }

    private val board = Board()

    private fun TestScope.copies() = ExpiringCopy(board, backgroundScope)

    private fun TestScope.pass(seconds: Int) {
        advanceTimeBy(seconds.seconds)
        runCurrent()
    }

    @Test
    fun theCopyIsStillThereAtFiftyNineSecondsAndGoneAtSixtyOne() = runTest {
        copies().copy("key line")
        pass(59)
        assertEquals("key line", board.text)
        pass(2)
        assertEquals(null, board.text)
    }

    @Test
    fun whatThePersonCopiedSinceStays() = runTest {
        val copies = copies()
        copies.copy("key line")
        board.text = "their own"
        pass(61)
        assertEquals("their own", board.text)
        board.text = "key line"
        copies.settle()
        assertEquals("key line", board.text, "the copy was given up once something else was there")
    }

    @Test
    fun aClipboardThatCannotBeReadIsLookedAtWhenTheAppIsInFrontAgain() = runTest {
        val copies = copies()
        copies.copy("key line")
        board.isHidden = true
        pass(61)
        assertEquals("key line", board.text)
        board.isHidden = false
        copies.settle()
        assertEquals(null, board.text)
    }

    @Test
    fun comingBackEarlyClearsNothingAndASecondCopyStartsAgain() = runTest {
        val copies = copies()
        copies.copy("first")
        pass(30)
        copies.settle()
        assertEquals("first", board.text)
        copies.copy("second")
        pass(31)
        assertEquals("second", board.text)
        pass(30)
        assertEquals(null, board.text)
    }
}
