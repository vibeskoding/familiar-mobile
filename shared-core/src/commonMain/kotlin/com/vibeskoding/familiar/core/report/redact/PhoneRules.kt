package com.vibeskoding.familiar.core.report.redact

/*
 * What a phone adds to the shared classes (DEC-179): keys and fingerprints, push tokens, pairing secrets, hosts and
 * users of SSH, and paths.
 */

/** The base64 characters of a SHA-256 fingerprint; ssh cuts the padding off. */
private const val FINGERPRINT_LENGTH = 43
private const val LARGEST_OCTET = 255

/** `20261224`: a date of eight digits is no pairing code. */
private val dateDigits = Regex("(?:19|20)[0-9]{2}(?:0[1-9]|1[0-2])(?:0[1-9]|[12][0-9]|3[01])")
private val homePart = Regex("/(?:home|Users)/")
private val sourceFile = Regex(
    """.*\.(?:js|jsx|ts|tsx|kt|kts|java|py|go|rs|rb|php|c|h|cpp|swift|vue|md|json|yml|yaml|toml|xml|css|html|sh|""" +
        "txt|log|gradle)",
    RegexOption.IGNORE_CASE,
)

private fun isDigit(character: Char) = character in '0'..'9'

private fun isLetter(character: Char) = character in 'a'..'z' || character in 'A'..'Z'

/** The prefixes whose broken tokens the shared rules leave. */
private const val TOKEN_PREFIX = "github_pat_|glpat-|ovsx[a-z]{0,4}_|xox[abposr]-|tskey-|do[opr]_v1_|hf_"
private const val SPLIT_PHONE_TOKEN = "(?<![A-Za-z0-9_])(?:$TOKEN_PREFIX)[A-Za-z0-9_.-]{0,200}" +
    """(?:(?:[ \t]{1,4}|[ \t]{0,4}\n[ \t]{0,8})$NOT_A_NAME(?=[A-Za-z0-9_-]{0,64}\d)""" +
    """(?=[A-Za-z0-9_-]{0,64}[A-Za-z])[A-Za-z0-9_-]{4,200}(?![A-Za-z0-9_-])){1,6}"""

/** Read alone, before the rest: what a shared rule would take only in part. An MD5 fingerprint reads like `.pgpass`. */
internal val phoneFirst = RuleClass(
    "phone-first",
    rule(SPLIT_PHONE_TOKEN, HIDDEN),
    rule("""(?<![\w:])(?:MD5:)?(?:[0-9a-f]{2}:){15}[0-9a-f]{2}(?![\w:])""", "i", "[fingerprint]"),
)

/** A fingerprint takes the lines after it until it has all its characters; the lines past that stay. */
private fun hiddenFingerprint(found: Found): Replacement {
    val lines = found.group(3).split('\n').drop(1)
    var length = found.group(2).length
    val used = lines.takeWhile { line -> (length < FINGERPRINT_LENGTH).also { length += line.trim().length } }.size
    val rest = lines.drop(used).joinToString("") { "\n$it" }
    val kept = found.group(1)
    val mark = "[fingerprint]"
    return Replacement(kept + mark + rest, kept.length, kept.length + mark.length)
}

private const val HOST_LABELS = """[A-Za-z0-9-]{1,63}(?:\.[A-Za-z0-9-]{1,63}){0,8}"""

/** A command of the SSH family with its options, up to the target. */
private const val SSH_COMMAND = """\b(?:ssh|scp|sftp|mosh|rsync)\b""" +
    """(?:[ \t]{1,4}-[A-Za-z0-9]{1,4}(?:[ \t]{1,4}(?!-)[A-Za-z0-9._=,:/~-]{1,128})?){0,8}[ \t]{1,4}"""

/**
 * They run after the secret rules and before the generic runs, names and paths, which would take these shapes apart or
 * label them less precisely.
 */
internal val phone = RuleClass(
    "phone",
    listOf(
        // A path below a root of the system or the storage. One with a home in it is left to the shared rules, which
        // know names with spaces.
        rule("""\b(?:content|file)://[^\s"'<>]+""", "i", "[path]"),
        ruleWhen(
            """(?<![\w~.:/\\<\]-])/(?:storage|sdcard|data|mnt|media|root|opt|srv|var|usr|etc|tmp|run)/[^\s"'<>|()]*""",
            "",
            "[path]",
        ) { run -> homePart !in run },
        Rule(
            """(?<![A-Za-z0-9])(SHA256:[ \t]?)([A-Za-z0-9+/_=-]{6,64})""" +
                """((?:\n[ \t]{0,8}[A-Za-z0-9+/_=-]{1,43}(?=[ \t]*(?:\n|$))){0,6})""",
            "",
            replacing = ::hiddenFingerprint,
        ),
        rule(
            """\b(?:ssh-(?:ed25519|rsa|dss)|ecdsa-sha2-nistp(?:256|384|521)|""" +
                """sk-(?:ssh-ed25519|ecdsa-sha2-nistp256)@openssh\.com)[ \t]{1,4}AAAA[A-Za-z0-9+/=]{16,}""" +
                """(?:[ \t]{1,4}[^\s@]{1,64}@[^\s]{1,64})?""",
            "[key]",
        ),
        // Passwords said in short or in Indonesian, in the forms the shared rules do not read.
        rule("""(?<![A-Za-z])(pw[ \t]{1,4}(?:is|adalah)\b[ \t]{0,4})(?![\s\[])[^\n]+""", "i", "{1}[redacted]"),
        rule(
            """\b((?:passwordku|sandiku|pw(?:ku|nya)|(?:sandi|pw|passcode)[ \t]{1,4}(?:saya|aku|ku|gue|gw|kami))\b""" +
                """[ \t]{0,4}(?:(?:[:=]|adalah\b|itu\b)[ \t]{0,4})?)(?![\s\[])[^\n]+""",
            "i",
            "{1}[redacted]",
        ),
        // Push tokens and endpoints: FCM, UnifiedPush and ntfy.
        rule("""(?<![A-Za-z0-9_-])[A-Za-z0-9_-]{6,64}:APA91[A-Za-z0-9_-]{20,}""", "[push token]"),
        rule(
            """\bhttps?://(?:[A-Za-z0-9-]{1,63}\.){0,8}(?:ntfy|unifiedpush)(?:\.[A-Za-z0-9-]{1,63}){0,8}""" +
                """(?::\d{1,5})?/[^\s"'<>]*""",
            "i",
            "[push token]",
        ),
        rule("""(?<![\w./-])ntfy\.[a-z]{2,8}/[^\s"'<>]+""", "i", "[push token]"),
        rule("""(\bntfy[ \t_-]{0,3}topic[ \t]{0,4}[:=]?[ \t]{0,4})(?![\s\[:=])[^\s,;]+""", "i", "{1}[push token]"),
        // Pairing codes, in digits or in letters, approval nonces, lease ids of the hook and names of keys.
        rule(
            """(?<!(?<!\w)(?:error|exit|status|http|response|return)[ \t_-]{0,3})(\b(?:(?:pairing|pair|approval)""" +
                """[ \t_-]{0,3}(?:code|pin)|pairing[ \t]{0,3}[:=]|code|pin)(?![A-Za-z])[^\d\n]{0,16})""" +
                """\d(?:[ -]?\d){5,11}(?!\d)""",
            "i",
            "{1}[pairing secret]",
        ),
        rule(
            """(\b[Pp]air(?:ing)?[ \t_-]{0,3}(?:[Cc]ode|[Pp]in)?[^A-Za-z0-9\n]{0,8})""" +
                """[A-Z0-9]{4}(?:[ -][A-Z0-9]{4}){1,3}(?![A-Za-z0-9])""",
            "{1}[pairing secret]",
        ),
        rule(
            """(\b(?:nonce|lease[ \t_-]{0,3}id|key[ \t_-]{0,3}alias)\b[ \t]{0,4}[:=]?[ \t]{0,4})""" +
                """(?:[0-9A-F]{8}(?:[ \t][0-9A-F]{1,8}){1,15}|(?![\s\[:=])(?=[^\s,;]{0,64}\d)[^\s,;]{6,})""",
            "i",
            "{1}[pairing secret]",
        ),
        // The target of a command, also with spaces around the @.
        rule("""($SSH_COMMAND)[A-Za-z0-9._-]{1,64}[ \t]{0,2}@[ \t]{0,2}$HOST_LABELS""", "{1}[user]@[host]"),
        rule("""(\bssh[ \t]{1,4})(?:[A-Za-z0-9-]{1,63}\.){1,8}[A-Za-z]{2,24}(?![\w.-])""", "{1}[host]"),
        // A path in quotes may hold spaces.
        Rule("""(["'`])((?:~[A-Za-z0-9_-]{0,32}|[A-Za-z]:)?[\\/][^"'`\n]{0,4096})\1""", "") { found ->
            val quote = found.group(1)
            val parts = found.group(2).count { it == '/' || it == '\\' }
            Replacement.around("$quote[path]$quote").takeIf { parts > 1 }
        },
        rule("""(?<![\w.~-])~[A-Za-z_][A-Za-z0-9_-]{2,31}(?=[\\/])[^\s"'<>|]*""", "~[user]/[path]"),
        rule("""(\bcd[ \t]{1,4})~[A-Za-z_][A-Za-z0-9_-]{2,31}(?![\w-])""", "{1}~[user]"),
    ),
)

/** What the shared classes and the known names leave that a report from a phone must not carry. */
internal val phoneAfter = RuleClass(
    "phone-after",
    listOf(
        // `user@host` without a dot in the host: with a dot it is an email or an SSH target already.
        rule(
            """(?<![\w.%+@#/:\]-])[A-Za-z_][A-Za-z0-9._-]{0,63}@[A-Za-z0-9-]{2,63}(?![A-Za-z0-9.@-])""",
            "[user]@[host]",
        ),
        rule("""(?<![\w.%+@#/:\]-])[A-Za-z_][A-Za-z0-9._-]{1,63}@(?=[ \t]*(?:\n|$))""", "[user]@"),
        // Names of private networks.
        rule(
            """(?<![\w.@-])(?:[A-Za-z0-9_-]{1,63}\.){1,10}""" +
                """(?:local|lan|internal|intranet|corp|localdomain|home\.arpa|ts\.net)(?![\w-]|\.\w)""",
            "i",
            "[host]",
        ),
        // Three labels or more in front of a port; a source file with a line number stays.
        ruleWhen(
            """(?<![\w.@/-])(?:[A-Za-z0-9-]{1,63}\.){2,10}[A-Za-z]{2,24}(?=:\d{2,5}(?!\d))""",
            "",
            "[host]",
        ) { name -> !sourceFile.matches(name) },
        rule("""(\b(?:host|hostname)[ \t]{0,4}[:=][ \t]{0,4})(?!\[)[A-Za-z0-9._-]{2,253}""", "i", "{1}[host]"),
        // Eight digits by themselves: a pairing code, when they are no date and no error code.
        ruleWhen(
            """(?<![\w.:/+-])(?<!\d[ -])(?<!(?<!\w)(?:error|exit|status)[ \t_-]{0,3}code[ \t:=]{0,4})""" +
                """\d{4}[ -]?\d{4}(?![\w:/+-]|\.\d|[ -]?\d)""",
            "i",
            "[pairing secret]",
        ) { run -> !dateDigits.matches(run.filter { it in '0'..'9' }) },
        // Dotted quads with leading zeros, also after a word and a dot; a part of a longer dotted number stays.
        ruleWhen("""(?<!\d\.?)\d{1,3}(?:\.\d{1,3}){3}(?!\.?\d)""", "", "[ip]") { run ->
            run.split('.').all { it.toInt() <= LARGEST_OCTET }
        },
        rule("""(?<![\w.])(?:[0-9a-f]{4}\.){2}[0-9a-f]{4}(?![\w.])""", "i", "[mac]"),
        // Any other absolute path of two parts or more, and a Windows path of two parts.
        rule("""(?<![\w~.:/\\<\]-])/[^/\s"'<>|()\[\]]{1,255}/[^\s"'<>|()]*""", "[path]"),
        rule("""(?<!\w)[A-Za-z]:\\{1,2}[^\\\s"'<>|]{1,255}\\[^\s"'<>|]*""", "[path]"),
        rule(
            """(?<![\w./\\-])(?:id_(?:rsa|dsa|ecdsa|ed25519)(?:_sk)?(?:\.pub)?|""" +
                """[\w-]{1,64}(?:\.[\w-]{1,64}){0,4}\.(?:pem|ppk))(?![\w-])""",
            "[key file]",
        ),
    ),
)

/**
 * A run that is long enough for a token, though too short for the shared rule (US-081.2). Only the text as it was typed
 * is read: joined around a removed character, a word and a short token would look like one long run.
 */
internal val typedRun = RuleClass(
    "typed-run",
    ruleWhen("""(?<![A-Za-z0-9_-])[A-Za-z0-9_-]{24,27}(?![A-Za-z0-9_-])""") { run ->
        run.any(::isDigit) && run.any(::isLetter)
    },
)
