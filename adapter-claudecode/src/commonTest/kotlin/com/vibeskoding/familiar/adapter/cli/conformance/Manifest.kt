package com.vibeskoding.familiar.adapter.cli.conformance

private const val MANIFEST_PATH = "MANIFEST.json"
private val COVERED_DIRECTORIES = listOf("cases", "fixtures")

private data class Listed(val path: String, val sha256: String)

private fun CorpusHost.readManifest(): Pair<List<Listed>, String> {
    val manifest = parseJsonFile(MANIFEST_PATH) as? Json.Obj ?: corpusError("$MANIFEST_PATH: not an object")
    val supported =
        (manifest.fields["schema"] as? Json.Num)?.value == 1.0 && manifest.fields["algorithm"].asText() == "sha256"
    val files = (manifest.fields["files"] as? Json.Arr)?.items
    val digest = manifest.fields["corpusSha256"].asText()
    if (!supported || files == null || digest == null) corpusError("$MANIFEST_PATH: unsupported manifest")
    val listed = files.map { entry ->
        val obj = entry as? Json.Obj ?: corpusError("$MANIFEST_PATH: bad file entry")
        Listed(
            requireRelativePath(obj.fields["path"].asText() ?: corpusError("$MANIFEST_PATH: entry without path")),
            obj.fields["sha256"].asText() ?: corpusError("$MANIFEST_PATH: entry without sha256"),
        )
    }
    if (listed.map { it.path }.toSet().size != listed.size) corpusError("$MANIFEST_PATH: a path is listed twice")
    return listed to digest
}

/**
 * Checks the files against `MANIFEST.json`: every listed file exists and has its SHA-256, no file under `cases/` or
 * `fixtures/` is unlisted, and `corpusSha256` is the SHA-256 of the `<sha256>  <path>` lines in manifest order (the
 * builder sorts them). Time O(total bytes);
 * space O(largest file), each file read once at most 1 MiB.
 */
internal fun CorpusHost.verifyManifest(): ManifestReport {
    val (listed, digest) = readManifest()
    val present = COVERED_DIRECTORIES.flatMap { listFiles(it) }.toSet()
    val missing = listed.filter { it.path !in present }.map { it.path }
    val changed = listed.filter { it.path in present && sha256Hex(readFile(it.path)) != it.sha256 }.map { it.path }
    val listedPaths = listed.map { it.path }.toSet()
    val unlisted = present.filter { it !in listedPaths }.sorted()
    val lines = listed.joinToString(separator = "") { "${it.sha256}  ${it.path}\n" }
    return ManifestReport(changed, missing, unlisted, sha256Hex(lines.encodeToByteArray()) == digest)
}
