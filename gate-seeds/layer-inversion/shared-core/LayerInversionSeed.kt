package com.vibeskoding.familiar.core.seed

import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme

/** Seeded violation: the domain layer imports the UI layer, an inward-to-outward dependency (TE-02). */
public fun seededThemeName(): String = FamiliarTheme::class.simpleName.orEmpty()
