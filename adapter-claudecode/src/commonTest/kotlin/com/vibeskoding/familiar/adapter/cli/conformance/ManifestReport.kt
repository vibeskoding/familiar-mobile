package com.vibeskoding.familiar.adapter.cli.conformance

/** What differs between `MANIFEST.json` and the files; [ok] only when nothing does. */
internal data class ManifestReport(
    /** Listed files whose SHA-256 differs from the manifest. */
    val changed: List<String>,
    /** Listed files that are absent. */
    val missing: List<String>,
    /** Files under `cases/` or `fixtures/` that the manifest does not list. */
    val unlisted: List<String>,
    /** The manifest's own `corpusSha256` matches its file list. */
    val digestOk: Boolean,
) {
    val ok: Boolean get() = changed.isEmpty() && missing.isEmpty() && unlisted.isEmpty() && digestOk
}
