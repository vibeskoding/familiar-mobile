package com.vibeskoding.familiar.adapter.cli.sessions

import com.vibeskoding.familiar.adapter.cli.isJobId
import com.vibeskoding.familiar.adapter.cli.jsonTree
import com.vibeskoding.familiar.adapter.cli.string
import com.vibeskoding.familiar.core.cache.IsoUtc
import com.vibeskoding.familiar.core.model.isSessionUuid
import com.vibeskoding.familiar.core.project.isAbsolutePath
import com.vibeskoding.familiar.core.session.TrashItem
import com.vibeskoding.familiar.core.session.TrashKind
import com.vibeskoding.familiar.core.session.TrashManifest
import com.vibeskoding.familiar.core.text.cleanName
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

private const val VERSION = "1"
private const val TOOL = "familiar"

/** As many items as familiar-vscode takes in one manifest; a longer one is damaged. */
private const val MOST_ITEMS = 10_000

/** The folder of a project below `projects`: the CLI turns every other character of its path into `-`. */
private const val PROJECT = "projects/[A-Za-z0-9-]+/"

private val TRASH_FOLDER = Regex("familiar-[0-9]{8}T[0-9]{6}Z(-[0-9]+)?")

/** True for the name of a folder that a delete of either product makes; only such a name reaches a script. */
internal fun isTrashFolder(name: String): Boolean = TRASH_FOLDER.matches(name)

/**
 * True when [path] is exactly where the files of this kind of session [sessionId] lie. Nothing else is ever moved: the
 * path comes from the computer or from a manifest that any program there can write. [sessionId] is a UUID.
 */
internal fun TrashKind.fits(path: String, sessionId: String): Boolean = when (this) {
    TrashKind.Transcript -> Regex("$PROJECT$sessionId\\.jsonl").matches(path)
    TrashKind.SessionFolder -> Regex("$PROJECT$sessionId").matches(path)
    TrashKind.Job -> path.startsWith("jobs/") && isJobId(path.removePrefix("jobs/"))
    TrashKind.SessionEnvironment -> path == "session-env/$sessionId"
    TrashKind.FileHistory -> path == "file-history/$sessionId"
    TrashKind.Tasks -> path == "tasks/$sessionId"
}

/** The kind the manifest calls [word], or `null`. */
internal fun trashKindOf(word: String?): TrashKind? = TrashKind.entries.firstOrNull { it.word == word }

/**
 * The manifest of a trash folder without its opening and its time: the script writes `{` and `createdAt` with the
 * clock of the computer in front of it. One line, so no text in it can end the here-document that carries it.
 */
internal fun manifestRest(sessionId: String, cwd: String, title: String, items: List<TrashItem>): String =
    buildJsonObject {
        put("version", JsonPrimitive(VERSION.toInt()))
        put("tool", TOOL)
        put("sessionId", sessionId)
        put("cwd", cwd)
        put("title", title)
        putJsonArray("items") {
            items.forEach { item ->
                addJsonObject {
                    put("kind", item.kind.word)
                    put("rel", item.path)
                }
            }
        }
    }.toString().removePrefix("{")

/** The manifest in [text], or `null` when it breaks any of its rules. It is untrusted. O(length). */
internal fun manifestOf(text: String): TrashManifest? = (jsonTree(text) as? JsonObject)?.let(::manifestIn)

private fun manifestIn(root: JsonObject): TrashManifest? {
    val isOurs = (root["version"] as? JsonPrimitive)?.content == VERSION && root["tool"].string() == TOOL
    val sessionId = root["sessionId"].string()?.takeIf { isOurs && isSessionUuid(it) }
    val items = sessionId?.let { itemsOf(root["items"], it) } ?: return null
    val cwd = root["cwd"].string()?.takeIf(::isAbsolutePath)
    val title = root["title"].string()
    val deletedAt = root["createdAt"].string()?.let(IsoUtc::parseMillis)
    return if (cwd != null && title != null && deletedAt != null) {
        TrashManifest(sessionId, cwd, cleanName(title), deletedAt, items)
    } else {
        null
    }
}

/** The items of a manifest, all of them good and each once, or `null`. */
private fun itemsOf(array: JsonElement?, sessionId: String): List<TrashItem>? {
    val entries = (array as? JsonArray)?.takeIf { it.size in 1..MOST_ITEMS } ?: return null
    val items = entries.mapNotNull { entry ->
        val item = entry as? JsonObject
        val kind = trashKindOf(item?.get("kind").string())
        val path = item?.get("rel").string()
        if (kind == null || path == null || !kind.fits(path, sessionId)) null else TrashItem(kind, path)
    }
    return items.takeIf { it.size == entries.size && it.mapTo(mutableSetOf(), TrashItem::path).size == it.size }
}
