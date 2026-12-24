package com.vibeskoding.familiar.core.files

/** What the app may do with a path of the computer. */
public enum class PathAccess {
    Allowed,

    /** Readable after the person agreed: the path is outside the project. */
    Outside,

    /** A secret, or a file of the agent's own folder. Never read, listed, saved or cached. */
    Protected,
}

private val SECRET_NAMES = setOf(".env", ".netrc", ".credentials.json", "credentials.json", ".claude.json")
private val SECRET_ENDINGS = listOf(".pem", ".key")
private const val SECRET_KEY_PREFIX = "id_"
private const val ENV_PREFIX = ".env."

/** Templates that a repository shares on purpose; they hold names, not values. */
private val ENV_TEMPLATES = setOf("example", "sample", "template", "dist")

/**
 * True when the file or folder called [name] holds a secret by its name (US-066.2). It is asked before any byte is
 * read, also for a name in a listing. O(n).
 */
public fun isSecretName(name: String): Boolean {
    val lower = name.lowercase()
    val environment = lower.startsWith(ENV_PREFIX) && lower.removePrefix(ENV_PREFIX) !in ENV_TEMPLATES
    return environment ||
        lower in SECRET_NAMES ||
        lower.startsWith(SECRET_KEY_PREFIX) ||
        SECRET_ENDINGS.any { lower.endsWith(it) }
}

/** The part of this path below [folder], an empty text for the folder itself, or null when it is outside. */
public fun String.below(folder: String, ignoreCase: Boolean = false): String? {
    val root = folder.trimEnd('/')
    return when {
        root.isEmpty() -> removePrefix("/")
        equals(root, ignoreCase) -> ""
        startsWith("$root/", ignoreCase) -> substring(root.length + 1)
        else -> null
    }
}

/**
 * Which paths a project's screens may read (SR-19, SR-28). Every path given here is a real path: the computer has
 * already followed the links and `..` in it.
 *
 * [agentFolders] are the configuration folders of the agent, the default one and the one in use. Inside them only
 * [READABLE] is open and everything else is refused, so a file that a new version of the agent adds is refused too.
 */
public class PathRules(public val project: String, private val agentFolders: Set<String>) {
    /** The rule for the real path [path]. O(length). */
    public fun accessTo(path: String): PathAccess = when {
        path.split('/').any(::isSecretName) || isAgentPrivate(path) -> PathAccess.Protected
        path.below(project) == null -> PathAccess.Outside
        else -> PathAccess.Allowed
    }

    /**
     * The folder is recognised without case, because some file systems ignore it; what is open in it is compared
     * exactly. Both choices refuse when in doubt.
     */
    private fun isAgentPrivate(path: String): Boolean = agentFolders.any { folder ->
        val inside = path.below(folder, ignoreCase = true)
        inside != null && !(READABLE.any { inside.below(it) != null } && inside.below(BACKUPS, ignoreCase = true) == null)
    }

    private companion object {
        val READABLE = listOf("projects", "familiar")

        /** Backups of the settings, which may hold values of the environment. */
        const val BACKUPS = "familiar/backup"
    }
}
