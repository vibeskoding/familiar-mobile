package com.vibeskoding.familiar.app.presentation.chat

import com.vibeskoding.familiar.core.render.MarkdownBlock
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PromptsTest {
    private val reply = ChatRow.Reply("9", MarkdownBlock.Rule)

    private fun rewound(expansion: Expansion) = ChatRow.Rewound("3/rewound", 1, expansion)

    @Test
    fun theMessageBeforeAndAfterAPlaceAreFound() {
        val first = listOf(ChatRow.Message("1", "a"), ChatRow.Message("1/1", "a goes on"))
        val prompts = Prompts.of(listOf(reply) + first + reply + ChatRow.Message("4", "b"))
        assertEquals(listOf(null, 1, 1, 1, 4, 4), (0..5).map(prompts::lastUpTo))
        assertEquals(listOf(1, 1, 4, 4, 4, null), (-1..4).map(prompts::firstAfter))
        assertEquals(null, prompts.lastUpTo(-1))
        assertTrue(Prompts.of(listOf(reply)).isEmpty)
    }

    @Test
    fun aMessageThatWasRewoundIsNone() {
        val end = ChatRow.Point("3/rewound/end", PointKind.RewoundEnd)
        val open = listOf(rewound(Expansion.Open), ChatRow.Message("3", "old"), end, ChatRow.Message("5", "new"))
        assertEquals(listOf(null, null, null, 3), (0..3).map(Prompts.of(open)::lastUpTo))
        val closed = listOf(rewound(Expansion.Closed), ChatRow.Message("5", "new"))
        assertEquals(1, Prompts.of(closed).lastUpTo(1))
    }
}
