package com.vibeskoding.familiar.ui.system.seed

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp

/** Seeded violation: a literal dp length in Compose code (TE-05). */
fun seededPadding(): Modifier = Modifier.padding(16.dp)
