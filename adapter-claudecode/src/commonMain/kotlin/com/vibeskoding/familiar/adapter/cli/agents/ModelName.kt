package com.vibeskoding.familiar.adapter.cli.agents

private const val VENDOR_PREFIX = "claude-"
private val FAMILY_AND_VERSION =
    Regex("""(?:claude-)?([a-z]+)-(\d{1,2})(?:-(\d{1,2}))?(?:-\d{6,8})?(?:\[[^\]]*\])?""")

/** The name of the model [id] for people: its family and version, or the id itself when it has another shape. O(n). */
internal fun readableModel(id: String): String {
    val parts = FAMILY_AND_VERSION.matchEntire(id)?.groupValues ?: return id.removePrefix(VENDOR_PREFIX)
    val (_, family, major, minor) = parts
    val version = if (minor.isEmpty()) major else "$major.$minor"
    return family.replaceFirstChar { it.uppercaseChar() } + " " + version
}
