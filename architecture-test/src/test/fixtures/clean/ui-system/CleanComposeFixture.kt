package com.vibeskoding.familiar.ui.system.theme.fixture

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Allowed inside the theme package: this is where token data becomes Compose colours and lengths. */
@Composable
fun CleanMenuItem(icon: Int, label: String, argb: Int, gap: Float) {
    val colour = Color(argb)
    val clear = Color.Transparent
    val none = Modifier.padding(0.dp)
    val spacing = Modifier.padding(gap.dp)
    label.length + icon + colour.hashCode() + clear.hashCode() + none.hashCode() + spacing.hashCode()
}
