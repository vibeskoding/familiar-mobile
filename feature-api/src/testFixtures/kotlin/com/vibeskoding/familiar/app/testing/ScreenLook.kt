package com.vibeskoding.familiar.app.testing

import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.LayoutDirection
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vibeskoding.familiar.core.design.DisplayDensity
import com.vibeskoding.familiar.core.design.Palette
import com.vibeskoding.familiar.core.design.Themes
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import kotlin.test.assertEquals

/** The ways a person may look at a screen that every screen must hold (TE-128, US-105.3, US-106). */
enum class ScreenLook(
    internal val fontScale: Float = 1f,
    internal val direction: LayoutDirection = LayoutDirection.Ltr,
    internal val palette: Palette = Themes.light,
    internal val density: DisplayDensity = DisplayDensity.Normal,
) {
    Plain,
    LargeText(fontScale = 1.3f),
    LargestText(fontScale = 2f),
    RightToLeft(direction = LayoutDirection.Rtl),
    Dark(palette = Themes.dark),
    Compact(density = DisplayDensity.Compact),
}

/** One width of each window class: the narrowest split window, a half-open foldable, a tablet. */
val everyWidth: List<Int> = listOf(300, 700, 1280)

private const val SCREEN = "screen-under-test"
private const val SCREEN_HEIGHT = 700
private const val MIN_TOUCH = 48f

/** Any size that no letter of this font fills with one pixel. */
private const val REAL_TEXT = 100f

/** Bounds are rounded to whole pixels. */
private const val ROUNDING = 1f

/**
 * Draws [content] in every [ScreenLook] at every one of [widths] and fails with the list of what does not hold: text
 * that is cut or leaves the window, a control without a name, and a control too small for a finger. Text that ends in
 * an ellipsis on purpose, and what lies outside a scrolling list, is no problem. It calls `setContent` itself.
 *
 * The test class needs `@GraphicsMode(GraphicsMode.Mode.NATIVE)`: without it a letter is one pixel wide. A text without
 * a size of its own does not grow with the setting of the phone; `FamiliarText` always has one.
 */
fun ComposeContentTestRule.assertEveryLookHolds(widths: List<Int> = everyWidth, content: @Composable () -> Unit) {
    check(Paint().apply { textSize = REAL_TEXT }.measureText("M") > 1f) { "The test class needs native graphics." }
    var look by mutableStateOf(ScreenLook.Plain)
    var width by mutableStateOf(widths.first())
    setContent {
        val override = DeviceConfigurationOverride.FontScale(look.fontScale) then
            DeviceConfigurationOverride.LayoutDirection(look.direction) then
            DeviceConfigurationOverride.ForcedSize(DpSize(width.dp, SCREEN_HEIGHT.dp))
        DeviceConfigurationOverride(override) {
            FamiliarTheme(look.palette, look.density) { Box(Modifier.fillMaxSize().testTag(SCREEN)) { content() } }
        }
    }
    val problems = widths.flatMap { wide ->
        ScreenLook.entries.flatMap { next ->
            width = wide
            look = next
            waitForIdle()
            (controlProblems() + textProblems()).map { "$next at $wide dp: $it" }
        }
    }
    assertEquals(emptyList(), problems)
}

private fun ComposeContentTestRule.controlProblems(): List<String> =
    onAllNodes(hasClickAction() and onTheScreen).fetchSemanticsNodes().mapNotNull { node ->
        val density = node.layoutInfo.density.density
        val touch = node.touchBoundsInRoot
        val isWhole = node.boundsInRoot.height >= node.size.height - ROUNDING
        val isSmall = minOf(touch.width, touch.height) / density < MIN_TOUCH - ROUNDING
        when {
            nameOf(node).isBlank() -> "a control without a name at ${node.boundsInRoot}"

            isWhole && isSmall ->
                "\"${nameOf(node)}\" is ${touch.width / density} x ${touch.height / density} dp to touch"

            else -> null
        }
    }

private fun ComposeContentTestRule.textProblems(): List<String> {
    val screen = onNodeWithTag(SCREEN).fetchSemanticsNode().boundsInRoot
    val hasLayout = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
    return onAllNodes(hasLayout and onTheScreen, useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { node ->
        val left = node.positionInRoot.x
        val leaves = left < screen.left - ROUNDING || left + node.size.width > screen.right + ROUNDING
        val isShort = node.boundsInRoot.height < node.size.height - ROUNDING
        when {
            isCut(node) -> "the text \"${nameOf(node)}\" is cut"

            leaves && !node.isInside(SemanticsProperties.HorizontalScrollAxisRange) ->
                "the text \"${nameOf(node)}\" leaves the window"

            isShort && !node.isInside(SemanticsProperties.VerticalScrollAxisRange) ->
                "the text \"${nameOf(node)}\" is covered at its top or end"

            else -> null
        }
    }
}

private val onTheScreen = hasAnyAncestor(hasTestTag(SCREEN))

private fun isCut(node: SemanticsNode): Boolean {
    val results = mutableListOf<TextLayoutResult>()
    val hasResult = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results) == true
    return hasResult && results.any { !it.endsOnPurpose() && it.needsMoreThan(node.size) }
}

/** The author gave the text a number of lines and an ellipsis, so the end may be missing. */
private fun TextLayoutResult.endsOnPurpose() =
    layoutInput.overflow == TextOverflow.Ellipsis && layoutInput.maxLines < Int.MAX_VALUE

/** `hasVisualOverflow` is no help: it is also set for a short text that did not use the whole width it was offered. */
private fun TextLayoutResult.needsMoreThan(size: IntSize): Boolean {
    val isTooHigh = multiParagraph.didExceedMaxLines || multiParagraph.height > size.height + ROUNDING
    val isTooWide = !layoutInput.softWrap && multiParagraph.maxIntrinsicWidth > size.width + ROUNDING
    return isTooHigh || isTooWide
}

private fun SemanticsNode.isInside(scroll: SemanticsPropertyKey<*>): Boolean =
    generateSequence(this) { it.parent }.any { scroll in it.config }

private fun nameOf(node: SemanticsNode): String {
    val descriptions = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    val texts = node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }
    val typed = listOfNotNull(node.config.getOrNull(SemanticsProperties.EditableText)?.text)
    return (descriptions + texts + typed).joinToString(" ")
}
