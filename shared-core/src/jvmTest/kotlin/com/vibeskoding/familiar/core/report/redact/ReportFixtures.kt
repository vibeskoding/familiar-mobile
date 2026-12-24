package com.vibeskoding.familiar.core.report.redact

import com.vibeskoding.familiar.core.digest.DigestJson
import com.vibeskoding.familiar.core.digest.DigestJsonReader
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** Reads the JSON fixtures of the report tests. */
internal object ReportFixtures {
    fun bytes(name: String): ByteArray =
        assertNotNull(javaClass.getResourceAsStream("/report/$name"), name).use { it.readBytes() }

    fun json(name: String): DigestJson = json(bytes(name))

    fun json(bytes: ByteArray): DigestJson = assertNotNull(DigestJsonReader.read(bytes.decodeToString()))
}

internal operator fun DigestJson.get(name: String): DigestJson? = assertIs<DigestJson.Obj>(this).members[name]

internal fun DigestJson?.items(): List<DigestJson> = (this as? DigestJson.Arr)?.items.orEmpty()

internal fun DigestJson?.text(): String = assertIs<DigestJson.Text>(this).value

internal fun DigestJson.textOf(name: String): String = get(name).text()

/** What every user of the command line has below the home folder. */
internal val cliFiles = listOf("/.claude/settings.json", "/.claude/settings.local.json", "/.claude/CLAUDE.md")

/** One recorded redaction: the input with what the phone knew, and what came out. */
internal class RedactionCase(json: DigestJson) {
    val input = json.textOf("in")
    val output = json.textOf("out")
    val hidden: Map<HiddenKind, Int> = assertIs<DigestJson.Obj>(json["hidden"]).members.entries
        .associate { (kind, count) -> kindOf(kind) to assertIs<DigestJson.Num>(count).value.toInt() }
    val redactor = Redactor(
        names = KnownNames(
            names = json["names"].items().map(::nameOf),
            chat = ChatLines(json["chat"].items().asSequence().map { it.text() }),
        ),
        hide = json["hide"].items().map { it.text() },
        publicFiles = cliFiles,
        device = json["device"]?.let(::deviceOf) ?: OwnDevice(),
    )

    private fun nameOf(pair: DigestJson): KnownName {
        val (text, mark) = pair.items().map { it.text() }
        return KnownName(text, NameKind.entries.first { it.mark == mark })
    }

    private fun kindOf(words: String): HiddenKind =
        HiddenKind.valueOf(words.split(' ').joinToString("") { it.replaceFirstChar(Char::uppercase) })
}

internal fun deviceOf(json: DigestJson): OwnDevice {
    val members = assertIs<DigestJson.Obj>(json).members
    fun part(name: String) = members[name]?.text().orEmpty()
    return OwnDevice(part("home"), part("user"), part("host"))
}
