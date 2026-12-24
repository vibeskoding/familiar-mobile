package com.vibeskoding.familiar.ui.system.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.vibeskoding.familiar.core.design.OverlayTokens
import com.vibeskoding.familiar.core.design.SpacingTokens
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme
import com.vibeskoding.familiar.ui.system.theme.TextRole
import com.vibeskoding.familiar.ui.system.theme.toColor
import com.vibeskoding.familiar.ui.system.theme.toComposeDp
import kotlinx.coroutines.delay

/** Short news that goes away by itself ("Copied", "Archived · Undo"), one after the other. */
@Stable
class Messages {
    private val waiting = mutableStateListOf<Message>()

    internal val current: Message? get() = waiting.firstOrNull()

    /** Shows [text] after the messages that wait already. The same text is not queued twice in a row. */
    fun show(text: String, action: NoticeAction? = null) {
        if (action != null || waiting.lastOrNull()?.text != text) waiting += Message(text, action)
    }

    internal fun finish(message: Message) {
        waiting -= message
    }
}

/** One message of the queue; two with the same text are still two. */
@Stable
internal class Message(val text: String, val action: NoticeAction?)

/** The queue of the window; the shell provides it and draws it with [MessageHost]. */
val LocalMessages = staticCompositionLocalOf { Messages() }

/** Draws the first message of [messages]. It stays longer when the person asked the system for more time. */
@Composable
fun MessageHost(messages: Messages, modifier: Modifier = Modifier) {
    val message = messages.current ?: return
    val palette = FamiliarTheme.palette
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(message) {
        val time = if (message.action == null) READ_MILLIS else ACT_MILLIS
        val asked = accessibility?.calculateRecommendedTimeoutMillis(
            originalTimeoutMillis = time,
            containsIcons = false,
            containsText = true,
            containsControls = message.action != null,
        )
        delay(asked ?: time)
        messages.finish(message)
    }
    Row(
        modifier = modifier
            .padding(SpacingTokens.section.toComposeDp())
            .widthIn(max = OverlayTokens.messageMaxWidth.toComposeDp())
            .shadow(OverlayTokens.elevation.toComposeDp(), boxShape)
            .background(palette.surface.surfaceVariant.toColor(), boxShape)
            .padding(SpacingTokens.edge.toComposeDp(), SpacingTokens.inline.toComposeDp())
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(SpacingTokens.section.toComposeDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FamiliarText(message.text, Modifier.weight(1f, fill = false), TextRole.Meta)
        message.action?.let { action ->
            FamiliarButton(
                label = action.label,
                onClick = {
                    messages.finish(message)
                    action.onClick()
                },
            )
        }
    }
}

private const val READ_MILLIS = 4_000L
private const val ACT_MILLIS = 8_000L
