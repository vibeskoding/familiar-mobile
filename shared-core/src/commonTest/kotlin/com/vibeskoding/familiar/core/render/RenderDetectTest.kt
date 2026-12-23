package com.vibeskoding.familiar.core.render

import kotlin.test.Test
import kotlin.test.assertEquals

private const val MANY = 200_000

/** What the corpus cannot hold: huge and hostile inputs. The rules themselves are the `renderDetect` cases. */
class RenderDetectTest {
    @Test
    fun nothingGivenIsSource() {
        assertEquals(RenderKind.Source, renderDetect(RenderInput()))
    }

    @Test
    fun hugeFieldsAreReadWithoutALimit() {
        val huge = "x".repeat(MANY)
        assertEquals(RenderKind.Source, renderDetect(RenderInput(lang = huge, mime = huge, name = huge, head = huge)))
        assertEquals(RenderKind.Json, renderDetect(RenderInput(name = "$huge/$huge.json")))
        assertEquals(RenderKind.Mermaid, renderDetect(RenderInput(lang = "mermaid $huge")))
    }

    @Test
    fun hostileHeadsThatRepeatAClueStaySource() {
        val heads = listOf(
            "<!--" + "-->".repeat(MANY),
            "{" + "\"type\"".repeat(MANY),
            "\u001b[".repeat(MANY),
            "<?xml".repeat(MANY),
        )
        for (head in heads) assertEquals(RenderKind.Source, renderDetect(RenderInput(head = head)))
    }

    @Test
    fun everyKindHasItsOwnKey() {
        assertEquals(RenderKind.entries.size, RenderKind.entries.map { it.key }.toSet().size)
    }
}
