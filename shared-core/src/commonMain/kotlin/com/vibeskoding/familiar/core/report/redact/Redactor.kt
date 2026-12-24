package com.vibeskoding.familiar.core.report.redact

/** A text as it may leave the phone, with how much of each kind was hidden. */
public data class RedactedText(val text: String, val hidden: Map<HiddenKind, Int>)

/**
 * Takes credentials, addresses, names, paths and chat out of a text before it can leave the phone in a report (US-212).
 *
 * The rules are those of familiar-vscode with the phone's own among them (DEC-179). They run over every form of the
 * text: as it is, and with terminal sequences, controls and invisible characters each removed or made a space, with
 * look-alike letters made plain and percent escapes decoded. What any rule finds in any form is taken out of the text
 * itself, so a form can only add redaction. In every form the secret rules run before the names, which could otherwise
 * take apart the word that a secret rule needs.
 *
 * Time O(forms x (rules + chosen texts) x length + total length of the names), space O(length). It never runs on the
 * main thread.
 */
public class Redactor internal constructor(
    private val names: KnownNames,
    private val hide: List<String>,
    private val publicFiles: List<String>,
    private val device: OwnDevice,
) {
    /** [publicFiles] are paths below a home, such as "/.tool/settings.json", that may stay: everybody has them. */
    public constructor(
        names: KnownNames = KnownNames.none,
        hide: List<String> = emptyList(),
        publicFiles: List<String> = emptyList(),
    ) : this(names, hide, publicFiles, OwnDevice())

    private val foldedDevice = device.folded()
    private val asWritten = Reading(device, publicFiles)
    private val asFolded = if (foldedDevice == device) asWritten else Reading(foldedDevice, publicFiles)
    private val chosen: List<Rule> =
        hide.map(::plainWords).filter { it.isNotBlank() }.map { rule(literally(it.trim()), CHOSEN) }

    /** The same without the chat, for text that the app itself wrote: a word in it is no quote. */
    internal fun withoutChat(): Redactor = Redactor(names.withoutChat(), hide, publicFiles, device)

    public fun redact(input: String): RedactedText {
        val lines = linesOf(input)
        val forms = noiseFormsOf(lines)
        val main = forms.all.first()
        val taken = mutableListOf<Taken>()
        val typed = FormText(input)
        // The text as typed, before any form of it: a name or a chosen text stands there as the person wrote it.
        readKnown(typed, taken)
        val asTyped = typed.after(plainText.rules)
        read(asWritten, asTyped, taken)
        asTyped.after(typedRun.rules, taken)
        readForms(forms, taken, except = setOf(asTyped.text))
        readDecoded(main, taken)
        if (taken.isEmpty()) return RedactedText(shownForm(lines), emptyMap())
        val text = main.masked(taken)
        return RedactedText(text, hiddenBetween(main.text, text))
    }

    /** Every rule over each distinct form; at a seam of a joined form a token or a name may start or end. */
    private fun readForms(forms: NoiseForms, taken: MutableList<Taken>, except: Set<String> = emptySet()) {
        forms.all.distinctBy { it.text }.filterNot { it.text in except }.forEach { read(asFolded, it, taken) }
        forms.joined.forEach { form ->
            taken += atSeams(asFolded.rules, form)
            taken += atSeams(chosen, form)
            names.finders.forEach { taken += it.atSeams(form) }
            taken += names.atNoise(form)
        }
    }

    /** Everything over one form. */
    private fun read(reading: Reading, form: FormText, taken: MutableList<Taken>) {
        readKnown(form, taken)
        reading.chains.forEach { chain -> form.after(chain, taken) }
        taken += atEdges(form, reading.device)
    }

    /** What the person chose to hide, the names this phone knows and its chat. */
    private fun readKnown(form: FormText, taken: MutableList<Taken>) {
        taken += names.chatLines.foundIn(form)
        form.after(chosen + names.finders, taken)
    }

    /**
     * Percent escapes can carry a name, a secret or noise: the decoded text is read like the input, and what it takes
     * out counts when that hides a word that the other forms show.
     */
    private fun readDecoded(main: FormText, taken: MutableList<Taken>) {
        if (!percentRuns.isIn(main.text)) return
        val forms = noiseFormsOf(main.after(listOf(decoded)))
        val found = mutableListOf<Taken>()
        readForms(forms, found)
        val first = forms.all.first()
        if (found.isNotEmpty() && shownWords(first.masked(taken)) != shownWords(first.masked(taken + found))) {
            taken += found
        }
    }
}

private const val PERCENT_RUN = "(?:%[0-9A-Fa-f]{2})++"
private const val ESCAPE_LENGTH = 3
private const val HEX = 16
private val percentRuns = compilePattern(PERCENT_RUN)
private val decoded = respell(PERCENT_RUN, ::decodedRun)

/** The text of a run of percent escapes; one that is not valid UTF-8 stays as it is written. */
// reason: "not UTF-8" is an answer here, not a failure
@Suppress("SwallowedException")
private fun decodedRun(run: String): String = try {
    run.chunked(ESCAPE_LENGTH).map { it.drop(1).toInt(HEX).toByte() }.toByteArray()
        .decodeToString(throwOnInvalidSequence = true)
} catch (_: CharacterCodingException) {
    run
}

/** All rules with the names of [device], as they run over one form. */
private class Reading(val device: OwnDevice, publicFiles: List<String>) {
    /** The rules of a chain run one after the other; the chains do not see each other's work. */
    val chains: List<List<Rule>> =
        listOf(
            listOf(phoneFirst),
            secretClasses + phone + personalClasses(device, publicFiles) + phoneAfter,
        ).plus(loneClasses.map(::listOf)).map { classes -> classes.flatMap { it.rules } }

    val rules: List<Rule> = chains.flatten()
}
