package com.vibeskoding.familiar.core.report.redact

/*
 * The classes that take credentials out of a report, in the order in which they run: a wider shape comes before the
 * narrower ones inside it. They are those of familiar-vscode (`docs/report-format.md` there), and the vectors both
 * products share test them. Every pattern is bounded or stands on a literal, so a pass is O(patterns x length).
 */

/** A prefix of a token that was broken over a space or a line is a token when its pieces together are this long. */
private const val MIN_SPLIT_BODY = 8

/**
 * Not a piece of a broken token but the name on the next line: words, each with at most 3 digits at its end, joined by
 * `_` or `-` and in front of `:` or `=`. Anything else in front of them is the rest of the token.
 */
internal const val NOT_A_NAME =
    """(?![A-Za-z]{1,40}\d{0,3}(?:[_-][A-Za-z]{1,40}\d{0,3}){0,8}["']?[ \t]{0,8}[:=])"""

/** A piece after a break: letters with digits, or 12 or more in both cases, so that a word after `ghp_` stays. */
private const val PIECE = """(?:(?=[A-Za-z_-]{0,200}\d)(?=[0-9_-]{0,200}[A-Za-z])|(?=[A-Za-z0-9_-]{12})""" +
    """(?=[A-Z0-9_-]{0,200}[a-z])(?=[a-z0-9_-]{0,200}[A-Z]))[A-Za-z0-9_-]{4,200}(?![A-Za-z0-9_-])"""

private const val SPLIT_TOKEN = """(?<![A-Za-z0-9_])(gh[pousr]_|sk-ant-)[A-Za-z0-9_-]{0,200}""" +
    """(?:[ \t\n]{1,8}$NOT_A_NAME$PIECE){1,4}"""

/** The parts of a name that say that its value is a secret. */
private const val SECRET_WORD = """(?:pass(?:word|wd|phrase)?|pwd|secret|token|api[_-]?key|access[_-]?key|""" +
    """private[_-]?key|client[_-]?secret|credential|[_-](?:key|auth|pat|pw)|""" +
    """(?<![A-Za-z0-9])pw(?![A-Za-z0-9_-])|(?<![A-Za-z])salt(?![A-Za-z]))"""
private const val NAMED_SECRET = """($SECRET_WORD[A-Za-z0-9_-]{0,80}\\{0,8}["'`*]{0,3}[ \t]{0,8}""" +
    """(?:=>|[:=]|%3[AD])[ \t]{0,8})([^\r\n]+)"""

/** `max_tokens=4096` and `tokens: 12000 of 200000` are counts, which reports about this tool often hold. */
private val count = Regex("""[0-9][0-9.,]{0,20}(?: (?:of|/) [0-9][0-9.,]{0,20})?[ \t]{0,8}""")

private val countedNames = listOf("tokens", "maxtoken", "max_token")

private fun hiddenUnlessCount(name: String, value: String): Replacement? {
    val isCount = countedNames.any { name.contains(it, ignoreCase = true) } && count.matches(value)
    return if (isCount) null else Replacement.around(name + HIDDEN)
}

/** A broken token after its prefix. */
private fun String.withoutPrefix(): String = if (startsWith("sk-ant-")) removePrefix("sk-ant-") else substringAfter('_')

/** What is written to slip past a rule (a full-width colon, an invisible character in a word) is made plain. */
internal val plainText = RuleClass(
    "plain-text",
    rule("""\u00A0""", " "),
    rule("""(?<![ \t])[ \t]{2,}(?=[:=])""", " "),
    rule("""([:=]>?)[ \t]{2,}""", "{1} "),
    rule("""(?<=[A-Za-z])[\u00AD\u200B-\u200D\u2060\uFEFF]+(?=[A-Za-z])""", ""),
    rule("""\uFF1A""", ":"),
    rule("""\uFF1D""", "="),
)

/** A key block, also one that is cut off. */
private val privateKey = RuleClass(
    "private-key",
    rule(
        """-----BEGIN [A-Z0-9 ]{0,40}KEY(?: BLOCK)?-----[\s\S]*?(?:-----END [A-Z0-9 ]{0,40}KEY(?: BLOCK)?-----|""" +
            """$)""",
        HIDDEN,
    ),
)

/** Short and newer token shapes; read alone, so that taking one never shortens a long run another rule counts. */
private val shortToken = RuleClass(
    "short-token",
    rule("""\b(?:gh[pousr]_[A-Za-z0-9]{4,}|tskey-[A-Za-z0-9-]{8,}|do[opr]_v1_[A-Za-z0-9]{8,})""", HIDDEN),
)

/** A token broken over a space or a line, and a JWT broken at a dot; read alone, so it sees every half. */
private val wrappedToken = RuleClass(
    "wrapped-token",
    ruleWhen(SPLIT_TOKEN) { run -> run.withoutPrefix().count { !it.isWhitespace() } >= MIN_SPLIT_BODY },
    rule(
        """(?<![A-Za-z0-9_-])eyJ[A-Za-z0-9_-]{4,2000}[ \t\n]{0,8}\.[ \t\n]{0,8}[A-Za-z0-9_-]{4,4000}[ \t\n]{0,8""" +
            """}\.(?:[ \t\n]{1,8}(?=[A-Za-z0-9_-]{8}))?[A-Za-z0-9_-]*""",
        HIDDEN,
    ),
)

/** A header that carries a credential: the rest of its line goes, however it is quoted or continued. */
private val authHeader = RuleClass(
    "auth-header",
    rule(
        """\b((?:proxy-)?authorization|set-cookie|cookie|x-api-key)(\\{0,8}["']?[ \t]{0,8}(?:[:=]|%3[AD]))""" +
            """[^\r\n]*(?:\r?\n[ \t]{1,64}[^\r\n]*)*+""",
        "i",
        "{1}{2} [redacted]",
    ),
)

private val bearer = RuleClass(
    "bearer",
    rule("""\b(bearer|basic)[ \t]{1,8}[A-Za-z0-9._~+/=-]{8,}""", "i", "{1} [redacted]"),
)

/** Up to the last @ of the run: a password may hold @, / or #. */
private val urlCredentials = RuleClass(
    "url-credentials",
    rule("""(?<![a-z0-9+.-])([a-z][a-z0-9+.-]{1,20}://)[^\s"'<>]{0,512}@""", "i", "{1}[redacted]@"),
)

private val webhook = RuleClass(
    "webhook",
    rule(
        """\b(hooks\.slack\.com/services/|discord(?:app)?\.com/api/webhooks/|api\.telegram\.org/bot)[^\s"'<>]+""",
        "i",
        "{1}[redacted]",
    ),
)

/** Forms of one product each: PHP, XML, server configurations, tools whose password flag stands alone. */
private val secretFamilies = RuleClass(
    "secret-families",
    rule(
        """(\bdefine[ \t]{0,8}\([ \t]{0,8}(["'])[A-Za-z0-9_.-]{0,60}?(?:PASSWORD|PASSWD|PWD|PASS|SECRET|TOKEN|""" +
            """KEY|SALT)[A-Za-z0-9_.-]{0,60}\2[ \t]{0,8},[ \t]{0,8})[^\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule(
        """(<(?:[A-Za-z0-9_.-]{0,40}:)?[A-Za-z0-9_.-]{0,40}(?:password|passwd|pwd|passcode|secret|token|""" +
            """api[_.-]?key)[A-Za-z0-9_.-]{0,40}(?:[ \t\r\n][^<>]{0,200})?>(?:<!\[CDATA\[)?)[^<\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule("""(\b(?:requirepass|masterauth)[ \t=]{1,8})[^\r\n]+""", "i", "{1}[redacted]"),
    rule("""((?:^|>)[ \t]{0,8}AUTH[ \t]{1,8})\S+(?:[ \t]{1,8}\S+)?[ \t]{0,8}$""", "m", "{1}[redacted]"),
    rule("""(\bredis-cli\b[^\r\n]{0,200}?[ \t]AUTH[ \t]{1,8})[^\r\n]+""", "i", "{1}[redacted]"),
    rule("""((?<![A-Za-z0-9])psk["']?[ \t]{0,8}[:=][ \t]{0,8})[^\r\n]+""", "i", "{1}[redacted]"),
    rule("""((?<![A-Za-z0-9])pre[_-]?shared[_-]?key["']?[ \t:=]{1,8})[^\r\n]+""", "i", "{1}[redacted]"),
    rule("""(\bmosquitto_[a-z]{2,8}\b[^\r\n]{0,300}?[ \t](?:-P|--pw)[ \t=]{0,8})[^\s]+""", "{1}[redacted]"),
    rule("""(\bmosquitto_passwd[ \t]{1,8}-b[ \t][^\r\n]{0,200}[ \t])[^\s]+""", "{1}[redacted]"),
    rule("""(\b(?:sqlcmd|bcp|osql)\b[^\r\n]{0,300}?[ \t]-P[ \t]{0,8})[^\s]+""", "{1}[redacted]"),
    rule(
        """(\bmongo(?:sh|dump|restore|export|import)?\b[^\r\n]{0,300}?[ \t]-p[ \t=]{0,8})(?![-\s])[^\s]+""",
        "{1}[redacted]",
    ),
    rule("""((?:^|[ \t])-(?:src|dest)?(?:store|key)pass(?:word)?[ \t=]{1,8})[^\s]+""", "m", "{1}[redacted]"),
    rule("""(\bkeytool\b[^\r\n]{0,300}?[ \t]-new[ \t]{1,8})[^\s]+""", "{1}[redacted]"),
    rule("""(\bvault[ \t]{1,8}login[ \t]{1,8}(?:-[^\s]{1,60}[ \t]{1,8}){0,8})(?![-\s])[^\s]+""", "{1}[redacted]"),
    rule("""(\bnet[ \t]{1,8}use[ \t]{1,8})(?=[^\r\n]{0,200}(?:\\\\|/user:))[^\r\n]+""", "i", "{1}[redacted]"),
)

/** More ways in which a command, a connection string or SQL carries a password. */
private val secretCommands = RuleClass(
    "secret-commands",
    rule("""((?<![A-Za-z0-9._-])[A-Za-z0-9._-]{1,64}:)[^\s@]{1,128}@(?=(?:tcp|unix)\()""", "{1}[redacted]@"),
    rule(
        """(?<![A-Za-z0-9_./-])[A-Za-z][A-Za-z0-9_$]{0,30}/[^\s/@]{1,64}@(?=[A-Z][A-Z0-9_]{1,30}(?![A-Za-z0-9_.""" +
            """-]))""",
        "[redacted]@",
    ),
    rule("""(\bidentified[ \t]{1,8}by[ \t]{1,8})[^\r\n;]+""", "i", "{1}[redacted]"),
    rule("""(\bset[ \t]{1,8}password[ \t]{1,8}to[ \t]{1,8})[^\r\n]+""", "i", "{1}[redacted]"),
    rule("""((?:^|[ \t])(?:-u|--user)[^\s:]{1,128}:)[^\s]+""", "m", "{1}[redacted]"),
    rule("""(\baz[ \t]{1,8}login\b[^\r\n]{0,200}?[ \t](?:-p|--password)[ \t=]{0,8})[^\s]+""", "{1}[redacted]"),
    rule("""(\bhtpasswd[ \t]{1,8}-[A-Za-z]{0,8}b[A-Za-z]{0,8}[ \t][^\r\n]{0,200}[ \t])[^\s]+""", "{1}[redacted]"),
    rule("""(\bldap[a-z]{0,12}\b[^\r\n]{0,200}?[ \t]-w[ \t]{0,8})[^\s]+""", "{1}[redacted]"),
    rule("""((?:^|[ \t])-U[ \t]{0,8}[^\s%]{1,64}%)[^\s]+""", "m", "{1}[redacted]"),
    rule("""(--passphrase[ \t=]{1,8})[^\s]+""", "{1}[redacted]"),
    rule("""(\becho[ \t]{1,8})[^|\r\n]{1,200}(?=\|[ \t]{0,8}sudo[ \t]{1,8}-S)""", "{1}[redacted] "),
    rule(
        """((?:password|passwd|pwd|secret|token|api[_-]?key)["']?[ \t]{0,8}=[ \t]{0,8}\r?\n)[^\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule(
        """((?:password|passwd|pwd|secret|token|api[_-]?key)["']?[ \t]{0,8}\r?\n[ \t]{0,8}[:=])[^\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule(
        """(\b[A-Za-z]{0,30}_(?:secret|token|password|access_key)[A-Za-z_]{0,30}[ \t]{1,8})(?=[^\s\d]{0,64}\d)""" +
            """[^\s=:]+""",
        "i",
        "{1}[redacted]",
    ),
)

/** Forms that name the secret without `name=value`: netrc, flags, markup, the next line, a list. */
private val secretForms = RuleClass(
    "secret-forms",
    rule("""(\b(?:machine|login)\b[^\r\n]{0,200}?[ \t]password[ \t]{1,8})\S+""", "{1}[redacted]"),
    rule("""(\bredis-cli\b[^\r\n]{0,200}?[ \t](?:-a|--pass)[ \t=]{0,8})\S+""", "{1}[redacted]"),
    rule("""(\b(?:zip|unzip)\b[^\r\n]{0,200}?[ \t]-P[ \t]{0,8})\S+""", "{1}[redacted]"),
    rule("""(--pass[ \t=]{1,8})\S+""", "{1}[redacted]"),
    rule("""((?:^|[ \t])-p)(?=\S{0,64}\d)(?=\S{0,64}[A-Za-z])[^\s=]{6,}""", "m", "{1}[redacted]"),
    rule(
        """(\b(?:[A-Z_]{0,30}(?:PASSWORD|PASSWD|TOKEN|SECRET)|pwd|PWD)[ \t]{1,8})(?=[^\s\d]{0,64}\d)\S+""",
        "{1}[redacted]",
    ),
    rule(
        """((?:key|name|type|id)=["'][^"'>\r\n]{0,40}(?:password|passwd|pwd|secret|token|key)""" +
            """[^"'>\r\n]{0,40}["'][^>\r\n]{0,200}?value=["'])[^"'\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule("""([?&](?:code|key)=)[^&\s"']+""", "i", "{1}[redacted]"),
    rule(
        """(\b(?:secrets|passwords|tokens|credentials):[ \t]{0,8}\r?\n)(?:[ \t]{0,16}-[^\r\n]*(?:\r?\n)?)++""",
        "i",
        "{1}[redacted]",
    ),
    rule(
        """((?:password|passwd|pwd|secret|token|api[_-]?key)["']?[ \t]{0,8}:[ \t]{0,8}\r?\n)[^\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule(
        """(\b(?:passwordnya|sandinya|kata[ \t]sandi(?:nya|[ \t](?:saya|ku))|password[ \t](?:saya|ku))""" +
            """\b[ \t]{0,8})[^\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule(
        """((?<![A-Za-z0-9._*-])[A-Za-z0-9._*-]{1,128}:(?:\d{2,5}|\*):[^:\s]{1,128}:[^:\s]{1,128}:)\S+""",
        "{1}[redacted]",
    ),
    rule("""((?:password|passwd|secret|token|api[_-]?key)%22%3A(?:%20)?(?:%22)?)[^&\s]+""", "i", "{1}[redacted]"),
)

/** Said in words, in a table, in markup or in a block, and the key files of other tools. */
private val secretShapes = RuleClass(
    "secret-shapes",
    rule(
        """(\b(?:password|passwd|passphrase|pwd|kata[ \t]sandi)[ \t]{1,8}(?:is|adalah)(?:[ \t]{0,8}:)""" +
            """?[ \t]{1,8})[^\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule(
        """((?:password|passwd|passphrase|secret|token|api[_-]?key|sandi)[ \t]{0,8}\|)[^\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule("""(?:PuTTY-User-Key-File|---- BEGIN SSH2 [A-Z ]{0,40}KEY)[\s\S]*""", HIDDEN),
    rule("""(<(?:password|passwd|pwd|secret|token|api[_-]?key)\b[^>\r\n]{0,80}>)[^<\r\n]+""", "i", "{1}[redacted]"),
    rule(
        """((?:pass(?:word|wd|phrase)?|secret|token|key)["']?[ \t]{0,8}[:=][ \t]{0,8})(?:[|>][+-]?)""" +
            """?(?:\r?\n[ \t]{1,64}[^\r\n]*)++""",
        "i",
        "{1}[redacted]",
    ),
    rule(
        """(\b(?:sshpass|docker[ \t]{1,8}login|podman[ \t]{1,8}login)\b[^\r\n]{0,200}?[ \t](?:-p|--password)""" +
            """[ \t=]{0,8})[^\s]+""",
        "{1}[redacted]",
    ),
    rule(
        """((?:["']auth(?=["'])|\bauth(?==)|sessionid|session_id|signing[_-]?key|account[_-]?key|\bsig|\botp|""" +
            """\bpin|\bsandi)["']?[ \t]{0,8}(?:[:=]|%3[AD])[ \t]{0,8})[^\r\n]+""",
        "i",
        "{1}[redacted]",
    ),
    rule("""(://)[^\s:/?#@]{1,128}:[^\s]{1,256}@""", "{1}[redacted]@"),
    rule(
        """(?<![A-Za-z0-9._-])([A-Za-z0-9._-]{1,64}:)[^\s:@/]{1,128}@(?=localhost\b|[A-Za-z0-9-]{1,63}:\d)""",
        "{1}[redacted]@",
    ),
)

/** A name that says "secret", and the rest of its line. */
private val namedSecret = RuleClass(
    "named-secret",
    Rule(NAMED_SECRET, "i") { found -> hiddenUnlessCount(found.group(1), found.group(2)) },
    rule("""(--?(?:password|passwd|token|secret|api-key)[ \t]{1,8})[^\r\n]+""", "i", "{1}[redacted]"),
    rule("""((?:^|[ \t])(?:-u|--user)[ \t]{1,8}[^\s:]{1,128}:)[^\s]+""", "m", "{1}[redacted]"),
    rule("""(\b(?:mysql|mysqldump|mariadb)\b[^\r\n]{0,200}?[ \t]-p)[^\s]+""", "{1}[redacted]"),
)

/** Tokens that a prefix gives away. */
private val knownToken = RuleClass(
    "known-token",
    rule(
        """\b(?:sk-[A-Za-z0-9_-]{8,}|gh[pousr]_[A-Za-z0-9]{8,}|github_pat_[A-Za-z0-9_]{8,}|""" +
            """glpat-[A-Za-z0-9_-]{8,}|npm_[A-Za-z0-9]{8,}|ovsx[a-z]{0,4}_[A-Za-z0-9_-]{8,}|""" +
            """xox[abposr]-[A-Za-z0-9-]{8,}|AKIA[0-9A-Z]{12,}|ASIA[0-9A-Z]{12,}|AIza[A-Za-z0-9_-]{20,}|""" +
            """ya29\.[A-Za-z0-9._-]{8,}|SG\.[A-Za-z0-9_-]{16,}\.[A-Za-z0-9_-]{16,}|(?:sk|rk|pk)_(?:live|test)""" +
            """_[A-Za-z0-9]{8,}|whsec_[A-Za-z0-9]{8,}|AGE-SECRET-KEY-1[A-Z0-9]+)""",
        HIDDEN,
    ),
)

private val jwt = RuleClass(
    "jwt",
    rule("""(?<![A-Za-z0-9_-])eyJ[A-Za-z0-9_-]{4,}\.[A-Za-z0-9_-]{4,}\.[A-Za-z0-9_-]*""", HIDDEN),
)

/** The classes that run one after the other. */
internal val secretClasses: List<RuleClass> = listOf(
    privateKey,
    authHeader,
    bearer,
    urlCredentials,
    webhook,
    secretFamilies,
    secretCommands,
    secretForms,
    secretShapes,
    namedSecret,
    knownToken,
    jwt,
)

/** The classes that read a text by themselves: what they take never shortens what another rule reads. */
internal val loneClasses: List<RuleClass> = listOf(shortToken, wrappedToken)
