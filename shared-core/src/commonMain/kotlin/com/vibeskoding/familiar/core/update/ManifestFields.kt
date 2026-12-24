package com.vibeskoding.familiar.core.update

import com.vibeskoding.familiar.core.digest.DigestJson
import com.vibeskoding.familiar.core.result.Outcome
import kotlin.math.floor

/** The one format version this app reads. */
private const val SCHEMA = 1L

/** Whole numbers above this are not exact in JSON (2^53). */
private const val MAX_EXACT = 9_007_199_254_740_992.0

private const val MILLIS_PER_SECOND = 1_000L

/** A manifest is current for at most 90 days (`02-architecture.md` section 10.2). */
private const val MAX_VALID_SECONDS = 90L * 24 * 60 * 60

private val HASH = Regex("[0-9a-f]{64}")
private val WEB_ADDRESS = Regex("https?://[!-~]+")

/** The name of a file that runs on every processor type; debug builds have only this one. */
private const val EVERY_PROCESSOR = "universal"

/**
 * Reads the fields of a payload whose signature holds. Every field is required except `halt`, `blocked` and `notes`.
 * Whether an address may be used is decided by [UpdatePolicy] with the prefixes of the app.
 *
 * `apks` has one file for each processor type (NFR-R7). The one for the first of [processors] is read; a release
 * without a file for this phone is as bad as one without any.
 */
internal class ManifestFields(private val processors: List<String>) {
    private class Bad(val field: String) : Exception()

    fun read(fields: DigestJson.Obj): Outcome<UpdateManifest, ManifestError> = try {
        Outcome.Success(manifest(fields))
    } catch (bad: Bad) {
        Outcome.Failure(ManifestError.Malformed(bad.field))
    }

    private fun manifest(fields: DigestJson.Obj): UpdateManifest {
        demand(fields.whole("schema") == SCHEMA, "schema")
        val issued = fields.whole("issuedAt")
        val until = fields.whole("validUntil")
        demand(until > issued && until - issued <= MAX_VALID_SECONDS, "validUntil")
        return UpdateManifest(
            channel = fields.channel(),
            versionCode = fields.positive("versionCode"),
            versionName = fields.text("versionName"),
            minSdk = fields.whole("minSdk").coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            file = file(fields),
            issuedAtMillis = issued * MILLIS_PER_SECOND,
            validUntilMillis = until * MILLIS_PER_SECOND,
            halt = fields.flag("halt"),
            blocked = blocked(fields),
            notesUrl = fields.matching("notesUrl", WEB_ADDRESS),
            notes = if ("notes" in fields.members) fields.text("notes") else "",
        )
    }

    private fun demand(holds: Boolean, field: String) {
        if (!holds) throw Bad(field)
    }

    private fun file(fields: DigestJson.Obj): ReleaseFile {
        val files = (fields.members["apks"] as? DigestJson.Obj)?.members.orEmpty()
        val apk = (processors + EVERY_PROCESSOR).firstNotNullOfOrNull { files[it] } as? DigestJson.Obj
            ?: throw Bad("apks")
        return ReleaseFile(
            url = apk.matching("url", WEB_ADDRESS),
            sizeBytes = apk.positive("size"),
            sha256 = apk.matching("sha256", HASH),
            signerSha256 = apk.matching("signerCertSha256", HASH),
            packageName = apk.text("packageName"),
        )
    }

    private fun blocked(fields: DigestJson.Obj): List<BlockedVersion> {
        val value = fields.members["blocked"] ?: return emptyList()
        val items = (value as? DigestJson.Arr)?.items ?: throw Bad("blocked")
        return items.map { item ->
            val entry = item as? DigestJson.Obj ?: throw Bad("blocked")
            BlockedVersion(entry.positive("versionCode"), entry.flag("security"))
        }
    }

    private fun DigestJson.Obj.channel(): ReleaseChannel {
        val key = text("channel")
        return ReleaseChannel.entries.firstOrNull { it.key == key } ?: throw Bad("channel")
    }

    private fun DigestJson.Obj.text(name: String): String =
        (members[name] as? DigestJson.Text)?.value?.takeIf { it.isNotBlank() } ?: throw Bad(name)

    private fun DigestJson.Obj.matching(name: String, shape: Regex): String =
        text(name).takeIf(shape::matches) ?: throw Bad(name)

    /** Zero or a positive whole number. */
    private fun DigestJson.Obj.whole(name: String): Long = (members[name] as? DigestJson.Num)?.value
        ?.takeIf { it in 0.0..MAX_EXACT && it == floor(it) }
        ?.toLong()
        ?: throw Bad(name)

    private fun DigestJson.Obj.positive(name: String): Long = whole(name).takeIf { it > 0 } ?: throw Bad(name)

    private fun DigestJson.Obj.flag(name: String): Boolean {
        val value = members[name] ?: return false
        return (value as? DigestJson.Bool)?.value ?: throw Bad(name)
    }
}
