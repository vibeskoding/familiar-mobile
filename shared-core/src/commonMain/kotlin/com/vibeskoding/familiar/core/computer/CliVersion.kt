package com.vibeskoding.familiar.core.computer

/** The start of what `--version` prints. More than nine digits a part is no version and would not fit a number. */
private val VERSION = Regex("""^\s*(\d{1,9})\.(\d{1,9})\.(\d{1,9})(?![\w.-])""")

/** A version of the command-line program on a computer. */
public data class CliVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<CliVersion> {
    override fun compareTo(other: CliVersion): Int =
        compareValuesBy(this, other, CliVersion::major, CliVersion::minor, CliVersion::patch)

    override fun toString(): String = "$major.$minor.$patch"

    public companion object {
        /** The version [text] starts with, or `null`. [text] is untrusted. O(length of the version). */
        public fun of(text: String): CliVersion? = VERSION.find(text)?.destructured?.let { (major, minor, patch) ->
            CliVersion(major.toInt(), minor.toInt(), patch.toInt())
        }
    }
}

/** The versions this app knows: nothing below [floor] can show a chat, nothing above [lastTested] was tried. */
public data class TestedRange(val floor: CliVersion, val lastTested: CliVersion) {
    /** What [version] means here; `null` stands for a version that could not be read (US-012.4). */
    public fun verdict(version: CliVersion?): VersionVerdict = when {
        version == null -> VersionVerdict.Unknown
        version < floor -> VersionVerdict.BelowFloor(version)
        version > lastTested -> VersionVerdict.Newer(version)
        else -> VersionVerdict.Tested(version)
    }
}

/** How the version of a computer stands to the [TestedRange] (US-012). */
public sealed interface VersionVerdict {
    public data object Unknown : VersionVerdict

    public data class BelowFloor(val version: CliVersion) : VersionVerdict

    public data class Tested(val version: CliVersion) : VersionVerdict

    public data class Newer(val version: CliVersion) : VersionVerdict
}

/**
 * The range shipped with this build (TE-22). The floor is the first version with a list of background sessions
 * (US-228.1); the upper end is the newest version the recorded screens and texts are from. A release raises it.
 */
public val SHIPPED_RANGE: TestedRange = TestedRange(floor = CliVersion(2, 1, 139), lastTested = CliVersion(2, 1, 357))
