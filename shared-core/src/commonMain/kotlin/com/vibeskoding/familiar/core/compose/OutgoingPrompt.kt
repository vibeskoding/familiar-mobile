package com.vibeskoding.familiar.core.compose

/** How far a message got. At most once: a message whose fate is unknown is [NotSent], never sent again by itself. */
public enum class PromptDelivery { Held, Sending, Sent, NotSent }

/** A message the person wrote. [attachmentPaths] are absolute paths on the computer. */
public data class OutgoingPrompt(
    val id: String,
    val text: String,
    val attachmentPaths: List<String> = emptyList(),
    val delivery: PromptDelivery = PromptDelivery.Held,
)
