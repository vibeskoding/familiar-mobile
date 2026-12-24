package com.vibeskoding.familiar.ui.system.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import com.vibeskoding.familiar.core.design.PointerTokens
import kotlinx.coroutines.launch

/**
 * What every element that can be clicked shows under a mouse or a finger (US-132.1): a thin layer of the text [colour]
 * over it. The theme sets it as the default, so a feature gets it without asking.
 */
internal data class PointerFeedback(private val colour: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        PointerFeedbackNode(interactionSource, colour)
}

private class PointerFeedbackNode(private val interactions: InteractionSource, private val colour: Color) :
    Modifier.Node(),
    DrawModifierNode {
    private var hovers = 0
    private var presses = 0

    override fun onAttach() {
        hovers = 0
        presses = 0
        coroutineScope.launch {
            interactions.interactions.collect { interaction ->
                when (interaction) {
                    is HoverInteraction.Enter -> hovers++
                    is HoverInteraction.Exit -> hovers--
                    is PressInteraction.Press -> presses++
                    is PressInteraction.Release, is PressInteraction.Cancel -> presses--
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        when {
            presses > 0 -> drawRect(colour, alpha = PointerTokens.PRESS_SHARE)
            hovers > 0 -> drawRect(colour, alpha = PointerTokens.HOVER_SHARE)
        }
    }
}
