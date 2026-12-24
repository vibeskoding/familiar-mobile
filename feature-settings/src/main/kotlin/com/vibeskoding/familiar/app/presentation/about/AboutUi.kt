package com.vibeskoding.familiar.app.presentation.about

import androidx.compose.runtime.Immutable
import com.vibeskoding.familiar.core.text.LicenceText
import com.vibeskoding.familiar.core.update.AppVersion

/** What the About page shows (US-079). [looksForUpdates] is false in a build that never asks for a new version. */
@Immutable
data class AboutUi(val version: AppVersion, val looksForUpdates: Boolean, val licences: List<LicenceText>)

/** The pages the app links to. Each one opens in the browser, and only after a tap (US-079.2). */
enum class AboutLink(val address: String) {
    Sponsors("https://github.com/sponsors/ifundeasy"),
    Saweria("https://saweria.co/ifundeasy"),
    Source("https://github.com/vibeskoding/familiar-mobile"),
    EditorExtension("https://marketplace.visualstudio.com/items?itemName=vibeskoding.familiar"),
}
