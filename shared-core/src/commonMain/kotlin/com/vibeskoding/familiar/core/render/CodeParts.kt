package com.vibeskoding.familiar.core.render

/**
 * [code] as the parts a list draws one below the other; nothing is left out, and code without a line is one empty part.
 * Time and space O(n) for n characters.
 */
public fun codeParts(code: MarkdownBlock.Code): List<MarkdownBlock.CodePart> {
    val pieces = textPieces(code.text)
    return pieces.mapIndexed { index, piece ->
        MarkdownBlock.CodePart(code, piece, isFirst = index == 0, isLast = index == pieces.lastIndex)
    }
}
