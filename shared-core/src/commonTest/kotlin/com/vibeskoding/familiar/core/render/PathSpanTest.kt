package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PathSpanTest {
    private fun pathsOf(text: String) = findPaths(text).map { it.path }

    @Test
    fun aPathIsFoundWhereverItStands() {
        val text = "See `src/main.kt:12`, (/etc/hosts) and [~/notes/a.md]; ./run ../b docs/plan/ .github/ci.yml#L3-L9."
        val paths = listOf("src/main.kt", "/etc/hosts", "~/notes/a.md", "./run", "../b", "docs/plan/", ".github/ci.yml")
        assertEquals(paths, pathsOf(text))
        val first = findPaths(text).first()
        assertEquals("src/main.kt:12", text.substring(first.start, first.end))
    }

    @Test
    fun aPathMayHaveAnyScript() {
        assertEquals(listOf("/データ/メモ.txt", "é/ü.kt"), pathsOf("/データ/メモ.txt é/ü.kt"))
    }

    @Test
    fun whatOnlyLooksLikeAPathIsLeftAlone() {
        val words = listOf(
            "", "/", "//", "../", "~/", "~5/10",
            "and/or", "application/json", "1/2.5", "10/12", "https://a.com/b.html", "a.com/b.html",
            "https://a.com/../b", "me@host/a.txt", "main.kt", "/clear", "src/*.kt", "a=/b/c.kt", "host:80/a.kt",
            """a\u202E/b.kt""", "~", "..", "./",
        )
        for (word in words) assertEquals(emptyList(), pathsOf(word), word)
    }

    @Test
    fun aPathThatGoesUpIsAlwaysFoundAndSoIsTheHomeOfSomebodyElse() {
        val paths = listOf(
            "src/../../../etc/passwd",
            "a.b/../../etc/hosts",
            "a=b/../../x",
            "src//../../../etc/passwd",
            "a/b/../../..",
            "~root/.ssh/id_rsa",
            "~other/a",
            "//etc/passwd",
        )
        for (path in paths) {
            assertEquals(listOf(path), pathsOf(path), path)
            assertEquals(listOf(path), pathsOf("($path)."), path)
            assertTrue(isOutside(path, "/home/me/app"), path)
        }
        assertEquals(listOf("src/../a"), pathsOf("src/../a."))
        assertFalse(isOutside("src/../a", "/home/me/app"))
    }

    @Test
    fun theHomeOfSomebodyElseIsNeverInside() {
        for (project in listOf("/", "/root", "/home/other", "/home/me/~root")) {
            assertTrue(isOutside("~root/a", project), project)
            assertTrue(isOutside("~other/a", project), project)
        }
    }

    @Test
    fun aPathInsideTheProjectIsNotOutside() {
        val paths = listOf("a.kt", "./a", "b/../a", "/home/me/app", "/home/me/app/", "/home/me/app/x/../a", "~/app/a")
        for (path in paths) assertFalse(isOutside(path, "/home/me/app"), path)
        assertFalse(isOutside("/anything", "/"))
        assertFalse(isOutside("~/a", "/root"))
    }

    @Test
    fun aPathThatLeavesTheProjectIsOutsideHoweverItIsWritten() {
        val paths = listOf(
            "..", "../app2/a", "b/../../a", "~/a", "~",
            "/etc/hosts", "/home/me/app2/a", "/home/me", "/home/me/app/../a",
        )
        for (path in paths) assertTrue(isOutside(path, "/home/me/app"), path)
        assertTrue(isOutside("~/app/a", "/srv/app"))
        assertTrue(isOutside("/home/me/App/a", "/home/me/app"))
    }

    @Test
    fun aLinkKeepsItsWordsAndEverythingElseIsMarked() {
        val link = InlineSpan(0, 8, InlineStyle.Link("http://x"))
        val line = RichLine("/a/b.txt /c/d.txt", listOf(link)).withPaths()
        assertEquals(listOf(link, InlineSpan(9, 17, InlineStyle.Path("/c/d.txt", isInCode = false))), line.spans)
        assertEquals(RichLine("plain"), RichLine("plain").withPaths())
    }
}
