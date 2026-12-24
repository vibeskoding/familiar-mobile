package com.vibeskoding.familiar.app.presentation.computers

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.connection.BackgroundStop

/** The times the background connection was ended for the app, and the one the person has not read yet. */
@Immutable
data class HealthUi(val stops: List<BackgroundStop> = emptyList(), val unseen: BackgroundStop? = null)
