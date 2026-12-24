package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals

class LinkCopyTest {
    private val project = "/home/ana/app"

    private fun file(path: String, relative: String? = null) = LinkCopy.File(path, relative)

    @Test
    fun anAddressIsCopiedAsItIsWritten() {
        val addresses = listOf(
            "https://a.example/x?q=1#y",
            "mailto:a@b.example",
            "javascript:alert(1)",
            "tel:+62",
            "#part",
            "//a.example/x",
            "file:///etc/hosts",
        )
        addresses.forEach { assertEquals(LinkCopy.Address(it), linkCopyOf(it, project), it) }
    }

    @Test
    fun hiddenCharactersStayVisibleInTheCopy() {
        assertEquals(LinkCopy.Address("https://a\\u202E.example"), linkCopyOf("https://a\u202E.example", project))
    }

    @Test
    fun noControlCharacterGoesToTheClipboard() {
        assertEquals(LinkCopy.Address("https://a\\u000Arm\\u0009x"), linkCopyOf("https://a\nrm\tx", project))
        assertEquals(file("/home/ana/app/a\\u000Ab.kt", "a\\u000Ab.kt"), linkCopyOf("a\nb.kt", project))
        assertEquals(file("a\\u000Db\\u001B.kt"), linkCopyOf("a\rb\u001B.kt", null))
    }

    @Test
    fun aPathInsideTheProjectHasBothForms() {
        val expected = file("/home/ana/app/src/a.kt", "src/a.kt")

        assertEquals(expected, linkCopyOf("src/a.kt", project))
        assertEquals(expected, linkCopyOf("./src/../src/a.kt", project))
        assertEquals(expected, linkCopyOf("/home/ana/app/src/a.kt", project))
        assertEquals(expected, linkCopyOf("~/app/src/a.kt", project))
    }

    @Test
    fun aPathOutsideTheProjectHasNoRelativeForm() {
        assertEquals(file("/home/ana/b.kt"), linkCopyOf("../b.kt", project))
        assertEquals(file("/home/ana/apps/a.kt"), linkCopyOf("/home/ana/apps/a.kt", project))
        assertEquals(file("/etc/passwd"), linkCopyOf("src/../../../../etc/passwd", project))
        assertEquals(file(project), linkCopyOf(".", project))
        assertEquals(file("~bob/a.kt"), linkCopyOf("~bob/a.kt", project))
    }

    @Test
    fun withoutTheProjectAPathStaysAsWritten() {
        assertEquals(file("src/a.kt:3"), linkCopyOf("src/a.kt:3", null))
        assertEquals(file("/etc/hosts"), linkCopyOf("/etc/hosts", null))
        assertEquals(file("~/a.kt"), linkCopyOf("~/a.kt", null))
    }

    @Test
    fun theLineAndTheColumnGoWithThePath() {
        fun copied(target: String) = (linkCopyOf(target, null) as LinkCopy.File).path

        assertEquals("/a.kt:12", copied("/a.kt:12"))
        assertEquals("/a.kt:12:5", copied("/a.kt:12:5"))
        assertEquals("/a.kt:12", copied("/a.kt#L12"))
        assertEquals("/a.kt:12", copied("/a.kt#L12-L20"))
        assertEquals("/a.kt", copied("/a.kt:0"))
        assertEquals("/a.kt", copied("/a.kt:2147483648"))
        assertEquals("/a.kt:2147483647", copied("/a.kt:2147483647"))
        assertEquals("a.kt:7", copied("a.kt:7"))
        assertEquals("C:/a.kt", copied("C:/a.kt"))
    }
}
