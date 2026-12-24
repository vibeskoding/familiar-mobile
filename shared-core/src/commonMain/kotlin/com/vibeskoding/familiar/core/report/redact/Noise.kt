package com.vibeskoding.familiar.core.report.redact

/** Terminal sequences (OSC, CSI, character set): a terminal draws nothing for them. */
private const val SEQUENCES = """(?:\x1B\]|\x9D)[^\x07\x1B\x9C\n]{0,4096}(?:\x07|\x1B\\|\x9C)?|""" +
    """(?:\x1B\[|\x9B)[0-?]{0,64}[ -/]{0,8}[@-~]|\x1B(?:[()][A-Za-z0-9]|[=>78])"""

/** C0 and C1 controls but tab and newline. */
private const val CONTROLS = """[\x00-\x08\x0B-\x1F\x7F-\x9F]"""

/** The same controls as percent escapes (`%00`, `%C2%85`): read as noise, never removed from the text that is shown. */
private const val PERCENT_CONTROLS = """%(?:0[0-8BbCcEeFf]|1[0-9A-Fa-f]|7[Ff]|[Cc]2%[89][0-9A-Fa-f])"""

/** The code points that Unicode calls default ignorable: nothing is drawn for them. */
private const val IGNORABLES = """[\u00AD\u034F\u061C\u115F\u1160\u17B4\u17B5\u180B-\u180F""" +
    """\u200B-\u200F\u202A-\u202E\u2060-\u206F\u3164\uFE00-\uFE0F\uFEFF\uFFA0""" +
    """\uFFF0-\uFFF8\x{1BCA0}-\x{1BCA3}\x{1D173}-\x{1D17A}""" +
    """\x{E0000}-\x{E0FFF}]"""

/** Marks that change the order in which a reader sees the characters. */
private const val BIDI_MARKS = """[\u061C\u200E\u200F\u202A-\u202E\u2066-\u2069]"""

private const val MAX_ACCENTS = 32
private const val LOOK_ALIKES = """[^\x00-\x7F]\p{M}{0,$MAX_ACCENTS}|[\x00-\x7F]\p{M}{1,$MAX_ACCENTS}"""
private const val WORDS = """[\p{L}\p{M}]+"""

/** Letters of Cyrillic and Greek that read as Latin ones, each before the letter it looks like. */
private const val DISGUISED = "\u0430a\u0435e\u043Eo\u0440p\u0441c\u0443y\u0445x\u0455s\u0456i\u0458j\u04BBh\u0501d" +
    "\u051Bq\u051Dw\u043Ak\u043Cm\u0442t\u0432b\u043Dh\u0410A\u0412B\u0415E\u041AK\u041CM\u041DH\u041EO\u0420P" +
    "\u0421C\u0422T\u0423Y\u0425X\u0405S\u0406I\u0408J\u03B1a\u03BFo\u03C1p\u03BDv\u03B9i\u03BAk\u03C5u\u0391A" +
    "\u0392B\u0395E\u0396Z\u0397H\u0399I\u039AK\u039CM\u039DN\u039FO\u03A1P\u03A4T\u03A7X\u03A5Y"

private val latin: Map<Char, Char> = DISGUISED.chunked(2).associate { it[0] to it[1] }

private val oneLineEnd = respell("""\r\n?|[\u2028\u2029]""") { "\n" }
private val noBidiMarks = respell(BIDI_MARKS) { "" }

/** What noise leaves behind: the text around it joins, or stands apart. */
private val gaps = listOf("", " ")

/** One kind of noise: how to find it, and how to take it out in both ways. */
private class NoiseKind(source: String) {
    private val pattern = compilePattern(source)
    private val removals = gaps.map { gap -> respell(source) { gap } }

    /** A text without this noise has one form only. */
    fun removalsFor(text: String): List<Rule> = if (pattern.isIn(text)) removals else removals.take(1)
}

private val sequences = NoiseKind(SEQUENCES)
private val controls = NoiseKind(CONTROLS)
private val anyControls = NoiseKind("$CONTROLS|$PERCENT_CONTROLS")
private val ignorables = NoiseKind(IGNORABLES)
private val percentControls = compilePattern(PERCENT_CONTROLS)

/** Normalising that hides nothing: invisible characters go, and a look-alike becomes what it looks like. */
private val folding = listOf(
    respell(IGNORABLES) { "" },
    respell(LOOK_ALIKES, ::plainForm),
    respell(WORDS, ::inLatin),
)

/** The plain form of a look-alike, unless that would put a space into a value and so end it early. */
private fun plainForm(run: String): String {
    val plain = nfkc(run)
    return if (plain.any(Char::isWhitespace) && run.none(Char::isWhitespace)) run else plain
}

/** Letters of other scripts become Latin only in a word that also holds Latin letters. */
private fun inLatin(word: String): String =
    if (word.any { it in 'a'..'z' || it in 'A'..'Z' }) word.map { latin[it] ?: it }.joinToString("") else word

/** The forms of a text without its noise; [joined] are those in which everything around the noise joins. */
internal class NoiseForms(val all: List<FormText>, val joined: List<FormText>)

/** The text with one kind of line end. */
internal fun linesOf(input: String): FormText = FormText(input).after(listOf(oneLineEnd))

/**
 * [lines] without terminal sequences, controls and invisible characters, each of them removed or made a space, in every
 * combination of the kinds it holds. A text with percent-encoded controls is formed twice: with them as text and with
 * them as controls. The first form of all is the one to show.
 */
internal fun noiseFormsOf(lines: FormText): NoiseForms {
    val readings = if (percentControls.isIn(lines.text)) listOf(controls, anyControls) else listOf(controls)
    val forms = readings.map { reading ->
        listOf(sequences, reading, ignorables)
            .fold(listOf(emptyList<Rule>())) { chosen, kind ->
                chosen.flatMap { before -> kind.removalsFor(lines.text).map { before + it } }
            }
            .map { removals -> folded(lines.after(removals)) }
    }
    return NoiseForms(forms.flatten(), forms.map { it.first() })
}

private fun folded(form: FormText): FormText = form.after(plainText.rules).after(folding).after(plainText.rules)

/** What the person sees of [lines] when nothing is taken out: accents, emoji and typography stay as they are. */
internal fun shownForm(lines: FormText): String {
    val removals = listOf(sequences, controls).map { it.removalsFor(lines.text).first() }
    return lines.after(removals).after(plainText.rules).after(listOf(noBidiMarks)).text
}

/** The form in which names, chosen texts and chat lines are compared. */
internal fun plainWords(text: String): String {
    val lines = linesOf(text)
    val removals = listOf(sequences, controls, ignorables).map { it.removalsFor(lines.text).first() }
    val joined = lines.after(removals).text
    val folded = nfkc(FormText(joined).after(folding.take(1)).text)
    return FormText(folded).after(folding.takeLast(1)).text
}

/** [text] as a name of this device is compared. */
internal fun foldedName(text: String): String = nfkc(FormText(text).after(folding.take(1)).text)
