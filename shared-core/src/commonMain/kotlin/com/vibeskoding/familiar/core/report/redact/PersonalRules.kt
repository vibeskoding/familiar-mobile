package com.vibeskoding.familiar.core.report.redact

/*
 * The classes that take addresses, names and paths out of a report. They run after the secret rules, in this order, and
 * are those of familiar-vscode like them.
 */

/** A run of this length with a letter in it is a key, also without a digit. */
private const val SURE_RUN = 32

/** A name of fewer characters than this is no name: taking it out would take words apart. */
internal const val MIN_NAME = 3

/** A bare base64 key with slashes: a long run that holds digits and both cases. */
private val base64Run = RuleClass(
    "base64-run",
    ruleWhen("""(?<![A-Za-z0-9/+])[A-Za-z0-9/+]{28,}={0,2}""") { run ->
        run.any { it in '0'..'9' } && run.any { it in 'a'..'z' } && run.any { it in 'A'..'Z' }
    },
)

/** `user@host:path` of a git or copy remote: the host and the repository both say who and what. */
private val remote = RuleClass(
    "remote",
    rule("""(?<![A-Za-z0-9._-])[A-Za-z0-9._-]{1,64}@[A-Za-z0-9.-]{1,255}:(?=[^\s\d])[^\s"'<>]+""", "[remote]"),
)

private val email = RuleClass(
    "email",
    Rule(
        """[\p{L}\p{N}._%+-]{1,64}(?:@|%40)[\p{L}\p{N}-]{1,63}(?:\.[\p{L}\p{N}-]{1,63}){1,8}""",
        "",
        oneOf = listOf("@", "%40"),
    ) { Replacement.around("[email]") },
)

/** Card, national id and phone numbers. */
private val number = RuleClass(
    "number",
    rule("""(?<![\w.])\d(?:[ -]?\d){12,18}(?![\w.])""", "[number]"),
    rule("""(?<![\w.+])(?:\+\d{1,3}|0)[ -]?8\d{1,3}(?:[ -]?\d{3,4}){2}(?!\d)""", "[phone]"),
    rule("""(?<![\w.+])\+\d{1,3}(?:[ -]?\(?\d{2,4}\)?){2,5}(?!\d)""", "[phone]"),
)

/** The address of a network card, a tax number and a landline number. */
private val identifier = RuleClass(
    "identifier",
    rule("""(?<![\w:])(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}(?![\w:])""", "i", "[mac]"),
    rule("""(?<![\d.])\d{2}\.\d{3}\.\d{3}\.\d-\d{3}\.\d{3}(?!\d)""", "[number]"),
    rule("""\(0\d{2,3}\)[ -]?\d{3,4}[ -]?\d{3,4}(?!\d)""", "[phone]"),
)

private val ipv4 = RuleClass(
    "ipv4",
    rule("""(?<![\d.])(?:(?:25[0-5]|2[0-4]\d|1?\d?\d)\.){3}(?:25[0-5]|2[0-4]\d|1?\d?\d)(?!\.?\d)""", "[ip]"),
)

private val ipv6 = RuleClass(
    "ipv6",
    rule(
        """(?<![\w:])(?:(?:[0-9a-f]{1,4}:){7}[0-9a-f]{1,4}|(?:[0-9a-f]{1,4}:){0,6}(?:[0-9a-f]{1,4})""" +
            """?::(?:[0-9a-f]{1,4}:){0,6}[0-9a-f]{1,4})(?:%[\w.]{1,20})?(?![\w:])""",
        "i",
        "[ip]",
    ),
)

/** The folder that the CLI names after a project holds the names of the user and the project. */
private val projectDir = RuleClass(
    "project-dir",
    rule("""(\bprojects[\\/]{1,2})-[^\\/\s"']{1,255}""", "{1}[project]"),
    rule("""(?<![A-Za-z0-9])-(?:home|Users)-[^\\/\s"']{1,255}""", "[project]"),
)

/** The home folder of some user. A name may hold spaces when a separator follows it. */
private val anyHome = RuleClass(
    "any-home",
    rule(
        """(?:[\\/](?:home|Users)[\\/]|\b[A-Za-z]:[\\/]{1,2}[Uu]sers[\\/]{1,2})(?:[^\\/\r\n"':]{1,64}(?=[\\/])|""" +
            """[^\\/\s"':]{1,64})""",
        "~",
    ),
)

/** Any other absolute path of three parts or more; the path of a web address is not one. */
private val absPath = RuleClass(
    "abs-path",
    rule("""(?<![\w~.:/\\])(?:[A-Za-z]:)?[\\/](?:[^\\/\s"'<>|]{1,255}[\\/]){2,}+[^\\/\s"'<>|]{0,255}""", "[path]"),
)

/**
 * A share on another machine, and what lies below a home: they name a server, a client or a project. [publicFiles] are
 * the files below a home that every user of the command line has, so their names say nothing.
 */
private fun privatePath(publicFiles: List<String>): RuleClass {
    val public = publicFiles.joinToString("|") { it.split('/').joinToString("""[\\/]""", transform = ::literally) }
    val exception = if (publicFiles.isEmpty()) "" else """(?!(?:$public)(?![\w.\\/]))"""
    return RuleClass(
        "private-path",
        rule("""(?<![\\\w])\\\\[A-Za-z0-9._$-]{1,255}\\[^\s"'<>|]*""", "[path]"),
        rule("""~$exception(?:[\\/]{1,2}[^\\/\s"'<>|]{1,255}){1,64}[\\/]?""", "~/[path]"),
    )
}

/** Any other long run of key characters. A very long word goes with it, which is the safe side. */
private val longRun = RuleClass(
    "long-run",
    ruleWhen("""[A-Za-z0-9_+=-]{28,}""") { run ->
        run.any { it in 'a'..'z' || it in 'A'..'Z' } && (run.length >= SURE_RUN || run.any { it in '0'..'9' })
    },
)

private val beforeOwnNames = listOf(base64Run, remote, email, number, identifier, ipv4, ipv6, projectDir)

/** This device as a computer knows itself; a phone has none of the three, and the shared vectors bring one. */
internal data class OwnDevice(val home: String = "", val user: String = "", val host: String = "") {
    /** The host as people write it: in full and without its domain. */
    val hostNames: List<String> get() = listOf(host, host.substringBefore('.'))

    fun folded() = OwnDevice(foldedName(home), foldedName(user), foldedName(host))

    fun classes(): List<RuleClass> = listOf(
        RuleClass("own-home", homeRules()),
        RuleClass("own-host", hostNames.flatMap { wholeWord(it, "[host]") }),
        RuleClass("own-user", wholeWord(user, "[user]")),
    )

    private fun homeRules(): List<Rule> {
        if (home.length < MIN_NAME) return emptyList()
        return listOf(home.replace("\\", "\\\\"), home, home.replace('\\', '/')).distinct()
            .map { rule(literally(it), "i", "~") }
    }
}

private fun wholeWord(name: String, mark: String): List<Rule> {
    if (name.length < MIN_NAME) return emptyList()
    return listOf(rule("(?<![A-Za-z0-9])${literally(name)}(?![A-Za-z0-9])", "i", mark))
}

private val syntaxCharacters = """\.*+?^${'$'}{}()|[]/""".toSet()

/** A pattern that finds [text] as it is written. */
internal fun literally(text: String): String =
    text.map { if (it in syntaxCharacters) "\\$it" else it.toString() }.joinToString("")

/** The classes after the secret rules, with the names of [device] before the homes and paths of others. */
internal fun personalClasses(device: OwnDevice, publicFiles: List<String>): List<RuleClass> =
    beforeOwnNames + device.classes() + listOf(anyHome, absPath, privatePath(publicFiles), longRun)
