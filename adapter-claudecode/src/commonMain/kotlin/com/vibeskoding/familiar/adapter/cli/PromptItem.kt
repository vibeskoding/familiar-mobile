package com.vibeskoding.familiar.adapter.cli

import com.vibeskoding.familiar.core.text.isBlankJs
import com.vibeskoding.familiar.core.text.trimJs
import com.vibeskoding.familiar.core.transcript.TranscriptItem
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

private val INTERRUPT_MARKERS = setOf("[Request interrupted by user]", "[Request interrupted by user for tool use]")

/**
 * The items of a prompt whose [content] is a string or blocks: its bubble when there is something to show, then one
 * [TranscriptItem.Unsupported] when it also holds a block that is neither text nor picture.
 */
internal fun promptItems(record: Int, content: JsonElement): List<TranscriptItem> {
    val unread = (content as? JsonArray).orEmpty().any { it.blockText() == null && !it.isBlock("image") }
    return listOfNotNull(bubbleOf(record, content), TranscriptItem.Unsupported(record).takeIf { unread })
}

private fun bubbleOf(record: Int, content: JsonElement): TranscriptItem? {
    val blocks = (content as? JsonArray).orEmpty()
    val mentions = splitMentions(promptText(content))
    val images = blocks.count { it.isBlock("image") } + mentions.imagePaths.size
    val text = viewText(mentions.text)
    return when {
        images == 0 && mentions.text.trimJs() in INTERRUPT_MARKERS -> TranscriptItem.Interrupted(record)

        !text.isBlankJs() || images > 0 || mentions.files.isNotEmpty() ->
            TranscriptItem.Prompt(record, text, images, mentions.imagePaths, mentions.files)

        else -> null
    }
}

/** The text a prompt's content holds, with the hidden blocks of each text cut out. */
private fun promptText(content: JsonElement): String = content.string()?.let(::stripHidden)
    ?: (content as? JsonArray).orEmpty()
        .mapNotNull { block -> block.blockText()?.let(::stripHidden)?.takeIf { it.isNotEmpty() } }
        .joinToString("\n\n")
