package com.vibeskoding.familiar.ui.system.render

import com.vibeskoding.familiar.core.render.InlineSpan
import com.vibeskoding.familiar.core.render.InlineStyle
import com.vibeskoding.familiar.core.render.RichLine
import com.vibeskoding.familiar.core.render.VisibleText
import com.vibeskoding.familiar.core.render.visibleProse
import com.vibeskoding.familiar.core.render.visibleText
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.HardLineBreak
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.Link
import org.commonmark.node.Node
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text

/** One node to read, or the end of the styled run that began at [start]. */
private sealed interface Step {
    data class Read(val node: Node) : Step

    data class Close(val start: Int, val style: InlineStyle) : Step
}

/**
 * Reads the text inside one block. It keeps its own stack instead of recursing: emphasis can be nested as deep as the
 * text is long. Time and space O(characters + nodes).
 */
internal class InlineReader {
    private val text = StringBuilder()
    private val spans = mutableListOf<InlineSpan>()
    private val steps = ArrayDeque<Step>()

    fun read(block: Node): RichLine {
        push(block)
        while (steps.isNotEmpty()) {
            when (val step = steps.removeLast()) {
                is Step.Read -> read(step)
                is Step.Close -> close(step)
            }
        }
        return RichLine(text.toString(), spans)
    }

    private fun push(parent: Node) {
        generateSequence(parent.lastChild) { it.previous }.forEach { steps.addLast(Step.Read(it)) }
    }

    private fun read(step: Step.Read) {
        when (val node = step.node) {
            is Text -> append(visibleProse(node.literal))
            is Code -> styled(InlineStyle.Code) { append(visibleText(node.literal)) }
            is HtmlInline -> append(visibleText(node.literal))
            is SoftLineBreak -> text.append(' ')
            is HardLineBreak -> text.append('\n')
            is Emphasis -> open(node, InlineStyle.Italic)
            is StrongEmphasis -> open(node, InlineStyle.Bold)
            is Strikethrough -> open(node, InlineStyle.Strike)
            is Link -> open(node, InlineStyle.Link(node.destination))
            is Image -> picture(node)
            else -> push(node)
        }
    }

    private fun open(node: Node, style: InlineStyle) {
        steps.addLast(Step.Close(text.length, style))
        push(node)
    }

    private fun close(step: Step.Close) {
        if (step.start < text.length) spans += InlineSpan(step.start, text.length, step.style)
    }

    /** A picture is never fetched: its address stands in its place, after its description (US-021.2). */
    private fun picture(node: Image) {
        steps.addLast(Step.Close(text.length, InlineStyle.Link(node.destination)))
        steps.addLast(Step.Read(Text(if (node.firstChild == null) node.destination else " (${node.destination})")))
        push(node)
    }

    private inline fun styled(style: InlineStyle, write: () -> Unit) {
        val start = text.length
        write()
        close(Step.Close(start, style))
    }

    private fun append(visible: VisibleText) {
        val start = text.length
        text.append(visible.text)
        visible.marks.forEach { spans += InlineSpan(start + it.start, start + it.end, InlineStyle.Hidden) }
    }
}
