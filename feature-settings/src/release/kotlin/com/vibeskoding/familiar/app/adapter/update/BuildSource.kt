package com.vibeskoding.familiar.app.adapter.update

import android.content.Context

/** A release build knows only the published releases. */
internal fun buildSource(context: Context): UpdateSource = publishedReleases(context.packageName)
