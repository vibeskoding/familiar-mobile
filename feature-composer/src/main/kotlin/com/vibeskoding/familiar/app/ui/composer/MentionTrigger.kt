package com.vibeskoding.familiar.app.ui.composer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import com.vibeskoding.familiar.app.presentation.composer.MENTION_MARK

/** Reports an `@` that was typed, not pasted, where a mention can start. It changes nothing. */
internal class MentionTrigger(private val onMention: (at: Int) -> Unit) : InputTransformation {
    @OptIn(ExperimentalFoundationApi::class)
    override fun TextFieldBuffer.transformInput() {
        if (changes.changeCount != 1) return
        val range = changes.getRange(0)
        val at = range.min
        val typedOne = range.length == 1 && changes.getOriginalRange(0).collapsed
        val starts = typedOne && charAt(at) == MENTION_MARK && (at == 0 || charAt(at - 1).isWhitespace())
        if (starts) onMention(at)
    }
}
