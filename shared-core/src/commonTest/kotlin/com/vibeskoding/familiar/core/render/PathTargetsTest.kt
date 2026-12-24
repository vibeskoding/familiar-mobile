package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PathTargetsTest {
    private val project = "/home/rin/shop/"

    @Test
    fun aPathIsAskedForWhereItLies() {
        assertEquals("/etc/hosts", pathOnComputer("/etc/hosts", project))
        assertEquals("/etc/hosts", pathOnComputer("/etc/hosts", null))
        assertEquals("/home/rin/shop/src/a.kt", pathOnComputer("src/a.kt", project))
        assertEquals("/home/rin/shop/../other/a.kt", pathOnComputer("../other/a.kt", project))
        assertEquals("/home/rin/shop/dök/ünïcode 📁.md", pathOnComputer("dök/ünïcode 📁.md", project))
        assertEquals("/home/rin/notes/a.md", pathOnComputer("~/notes/a.md", project))
        assertEquals("/home/rin", pathOnComputer("~/", project))
    }

    @Test
    fun whatCannotBeToldIsNotAskedFor() {
        assertNull(pathOnComputer("", project))
        assertNull(pathOnComputer("src/a.kt", null))
        assertNull(pathOnComputer("~/a.md", null))
        assertNull(pathOnComputer("~/a.md", "/srv/shop"))
        assertNull(pathOnComputer("~kim/a.md", project))
        assertNull(pathOnComputer("src/a\u202ekt.txt", project))
        assertNull(pathOnComputer("src/a\u0000.kt", project))
    }

    @Test
    fun theLineAfterAPathIsRead() {
        assertEquals(12, lineNamed("a.kt:12"))
        assertEquals(12, lineNamed("a.kt:12:5"))
        assertEquals(7, lineNamed("a.kt#L7"))
        assertEquals(7, lineNamed("a.kt#L7-L20"))
        assertNull(lineNamed("a.kt"))
        assertNull(lineNamed("a.kt:"))
        assertNull(lineNamed("a.kt:99999999999999999999"))
    }

    @Test
    fun aLinkTargetNamesAFileOnlyWithoutASchemeAQueryOrAnAnchor() {
        assertEquals("src/a.kt", linkedPath("src/a.kt"))
        assertEquals("README.md", linkedPath("README.md#L3"))
        assertEquals("./a.kt", linkedPath("./a.kt:40"))
        assertNull(linkedPath(""))
        assertNull(linkedPath("#usage"))
        assertNull(linkedPath("https://example.com/a.kt"))
        assertNull(linkedPath("mailto:rin@example.com"))
        assertNull(linkedPath("javascript:alert(1)"))
        assertNull(linkedPath("a.html?x=1"))
    }
}
