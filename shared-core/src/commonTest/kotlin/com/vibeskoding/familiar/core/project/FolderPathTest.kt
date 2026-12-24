package com.vibeskoding.familiar.core.project

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FolderPathTest {
    @Test
    fun aPathIsTakenApart() {
        assertEquals(listOf("/" to "/"), stepsOf("/").map { it.name to it.path })
        val steps = listOf("/" to "/", "home" to "/home", "a b" to "/home/a b", "é" to "/home/a b/é")
        assertEquals(steps, stepsOf("/home/a b/é/").map { it.name to it.path })
        assertEquals(listOf("/", "/a", "/a//b"), stepsOf("/a//b").map { it.path })
    }

    @Test
    fun parentsEndAtTheRoot() {
        assertEquals("/a", parentOf("/a/b/"))
        assertEquals("/", parentOf("/a"))
        assertNull(parentOf("/"))
        assertNull(parentOf("//"))
    }

    @Test
    fun namesAndChildren() {
        assertEquals("/", nameOfPath("/"))
        assertEquals("b", nameOfPath("/a/b/"))
        assertEquals("/b", childOf("/", "b"))
        assertEquals("/a/b", childOf("/a/", "b"))
    }

    private fun typed(text: String) = typedPath(text, current = "/w/app", home = "/home/me")

    @Test
    fun whatIsTypedBecomesAnAbsolutePath() {
        assertEquals("/home/me", typed("~"))
        assertEquals("/home/me/src", typed("~/src/"))
        assertEquals("/home/me", typed("~/"))
        assertEquals("/etc", typed("/etc//"))
        assertEquals("/", typed("/"))
        assertEquals("/w/app/日本 語", typed("日本 語"))
        assertEquals("/w/app/../lib", typed("../lib"))
        assertEquals("/w/app/~other", typed("~other"))
        assertNull(typed(""))
        assertNull(typed("  "))
    }
}
