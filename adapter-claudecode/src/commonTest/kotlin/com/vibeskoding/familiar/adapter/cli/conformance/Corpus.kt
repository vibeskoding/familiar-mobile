package com.vibeskoding.familiar.adapter.cli.conformance

/** Where the corpus files are read from; the JVM binding reads a folder, a test can hold the files in memory. */
internal interface CorpusHost {
    /** Corpus-relative `/` paths of every regular file below [directory], sorted; empty when it does not exist. */
    fun listFiles(directory: String): List<String>

    /** The bytes of the regular file at [path], or `null` when there is none. */
    fun readBytes(path: String): ByteArray?

    /** Lower-case hex SHA-256 of [bytes]. */
    fun sha256Hex(bytes: ByteArray): String
}

/** The corpus breaks its own format (FORMAT.md); it is a defect of the corpus, not of the code under test. */
internal class CorpusException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Fails with a [CorpusException]; a function that returns [Nothing] keeps each validation to one line. */
internal fun corpusError(message: String, cause: Throwable? = null): Nothing = throw CorpusException(message, cause)

/** What a case expects of the call: a result, or a language-neutral error code. */
internal sealed interface Expectation {
    data class Ok(val value: Json) : Expectation

    data class Error(val code: String) : Expectation
}

internal data class Case(val id: String, val input: List<Json>, val expect: Expectation)

internal data class Suite(val function: String, val cases: List<Case>)

private const val SCHEMA_VERSION = 1.0
internal const val MAX_FILE_BYTES: Int = 1024 * 1024
private const val CASES_DIRECTORY = "cases"
private const val FILE_DIRECTIVE = "\$file"
private const val JSON_DIRECTIVE = "\$json"
private val DIRECTIVES = setOf(FILE_DIRECTIVE, JSON_DIRECTIVE)
private val ERROR_CODES = setOf("invalid-json", "not-array", "name-starts-with-dash", "invalid-session-id")
private val CASE_ID = Regex("[a-z0-9][a-z0-9-]*")
private val FUNCTION_NAME = Regex("[A-Za-z][A-Za-z0-9]*")

/**
 * Checks that [path] is a corpus-relative path: `/` separators, not absolute, no empty, `.` or `..` segment, no NUL, no
 * backslash. Throws [CorpusException] otherwise. O(length of the path).
 */
internal fun requireRelativePath(path: String): String {
    val segments = path.split('/')
    val unsafe =
        path.isEmpty() || '\u0000' in path || '\\' in path || segments.any { it.isEmpty() || it == "." || it == ".." }
    if (unsafe) corpusError("path leaves the corpus or is not relative: '$path'")
    return path
}

/** The bytes of the file at [path], refusing an unsafe path, a missing file and one over [MAX_FILE_BYTES]. */
internal fun CorpusHost.readFile(path: String): ByteArray {
    val bytes = readBytes(requireRelativePath(path)) ?: corpusError("not a regular file: $path")
    if (bytes.size > MAX_FILE_BYTES) corpusError("over $MAX_FILE_BYTES bytes: $path")
    return bytes
}

private fun CorpusHost.readText(path: String): String = try {
    readFile(path).decodeToString(throwOnInvalidSequence = true)
} catch (e: CharacterCodingException) {
    corpusError("not UTF-8: $path", e)
}

/**
 * Replaces `{"$file": p}` by the UTF-8 text of `p` and `{"$json": p}` by its parsed JSON, anywhere inside [value]. Any
 * other `$` key, or a directive next to another key, is a [CorpusException]. O(size of [value] plus the files read).
 */
internal fun CorpusHost.resolveDirectives(value: Json): Json = when (value) {
    is Json.Arr -> Json.Arr(value.items.map { resolveDirectives(it) })
    is Json.Obj -> resolveObject(value)
    Json.Null, is Json.Bool, is Json.Num, is Json.Str -> value
}

private fun CorpusHost.resolveObject(obj: Json.Obj): Json {
    val reserved = obj.fields.keys.filter { it.startsWith('$') }
    if (reserved.isEmpty()) return Json.Obj(obj.fields.mapValues { resolveDirectives(it.value) })
    val key = reserved.singleOrNull()?.takeIf { it in DIRECTIVES }
    if (obj.fields.size != 1 || key == null) {
        corpusError("unknown or mixed directive: ${obj.fields.keys.joinToString(",")}")
    }
    val path = obj.fields.getValue(key).asText() ?: corpusError("directive $key needs a string path")
    return if (key == FILE_DIRECTIVE) Json.Str(readText(path)) else parseJsonFile(path)
}

/** The parsed JSON of the file at [path]; a syntax error is a [CorpusException]. */
internal fun CorpusHost.parseJsonFile(path: String): Json = try {
    JsonReader.parse(readText(path))
} catch (e: JsonSyntaxException) {
    corpusError("$path is not JSON", e)
}

private fun field(obj: Json.Obj, name: String, where: String): Json =
    obj.fields[name] ?: corpusError("$where: missing '$name'")

private fun CorpusHost.parseExpectation(raw: Json, where: String): Expectation {
    val obj = raw as? Json.Obj ?: corpusError("$where: expect must be an object")
    val key = obj.fields.keys.singleOrNull()
    return when (key) {
        "ok" -> Expectation.Ok(resolveDirectives(obj.fields.getValue(key)))

        "error" -> {
            val code = obj.fields.getValue(key).asText()
            if (code == null || code !in ERROR_CODES) corpusError("$where: unknown error code $code")
            Expectation.Error(code)
        }

        else -> corpusError("$where: expect needs exactly one of ok, error")
    }
}

private fun CorpusHost.parseCase(function: String, raw: Json, seen: MutableSet<String>): Case {
    val obj = raw as? Json.Obj ?: corpusError("$function: a case must be an object")
    val id = field(obj, "id", function).asText()
    val where = "$function/$id"
    if (id == null || !CASE_ID.matches(id)) corpusError("$where: bad id")
    if (!seen.add(id)) corpusError("$where: duplicate id")
    val input = field(obj, "input", where) as? Json.Arr ?: corpusError("$where: input must be an array")
    return Case(id, input.items.map { resolveDirectives(it) }, parseExpectation(field(obj, "expect", where), where))
}

private fun CorpusHost.loadSuite(path: String): Suite {
    val doc = parseJsonFile(path) as? Json.Obj ?: corpusError("$path: not an object")
    if ((doc.fields["schema"] as? Json.Num)?.value != SCHEMA_VERSION) corpusError("$path: schema must be 1")
    val function = doc.fields["function"].asText()
    if (function == null || !FUNCTION_NAME.matches(function)) corpusError("$path: bad function name")
    if (path != "$CASES_DIRECTORY/$function.json") corpusError("$path: file name must equal the function name")
    val cases = (doc.fields["cases"] as? Json.Arr)?.items?.takeIf { it.isNotEmpty() }
        ?: corpusError("$path: no cases")
    val seen = mutableSetOf<String>()
    return Suite(function, cases.map { parseCase(function, it, seen) })
}

/** Every suite of `cases/`, in file-name order. O(total bytes of the cases and fixtures read). */
internal fun CorpusHost.loadCorpus(): List<Suite> =
    listFiles(CASES_DIRECTORY).filter { it.endsWith(".json") }.map { loadSuite(it) }
