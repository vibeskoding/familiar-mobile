package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.adapter.cli.string
import com.vibeskoding.familiar.core.signing.Sha256
import com.vibeskoding.familiar.core.signing.hex
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** The version of the hook protocol that this app speaks. */
internal const val HOOK_PROTOCOL = 1

/**
 * `host.json` on the computer: which computer an answer is for, the [bundle] in use and the settings lists that an
 * install [created], so that any phone can remove them again.
 */
internal data class HostManifest(val hostId: String, val bundle: String, val created: List<String>, val protocol: Int) {
    val text: String
        get() = JsonObject(
            mapOf(
                "v" to JsonPrimitive(protocol),
                "hostId" to JsonPrimitive(hostId),
                "bundle" to JsonPrimitive(bundle),
                "created" to JsonArray(created.map(::JsonPrimitive)),
            ),
        ).toString()

    companion object {
        private val HOST_ID = Regex("[0-9a-f-]{36}")

        /** The manifest in [text], or null when it is not one. It is untrusted: the id ends up in a settings entry. */
        fun parse(text: String): HostManifest? {
            val fields = (if (isJson(text)) Json.parseToJsonElement(text) as? JsonObject else null) ?: return null
            val hostId = fields["hostId"].string()?.takeIf(HOST_ID::matches)
            val protocol = (fields["v"] as? JsonPrimitive)?.intOrNull
            val created = (fields["created"] as? JsonArray).orEmpty().mapNotNull { it.string() }
            return if (hostId == null || protocol == null) {
                null
            } else {
                HostManifest(hostId, fields["bundle"].string().orEmpty(), created, protocol)
            }
        }
    }
}

/**
 * What this phone installed on one computer. It is the trust anchor on the phone's side: the computer's files are
 * compared with it before every lease and every answer. It holds public keys and digests, no secret.
 */
internal data class HookRecord(
    val place: HookPlace,
    val userHome: String,
    val manifest: HostManifest,
    val signers: SignerFile,
    val settingsSha: String,
) {
    val entries: HookEntries get() = HookEntries(place, manifest.hostId, userHome)

    /** The listing of [HookScripts.watch] when nothing changed. */
    fun listing(sha256: Sha256): String = """
        link ${manifest.bundle}
        file ${sha256.hex(signers.text)} allowed_signers
        file ${sha256.hex(manifest.text)} host.json
        file ${manifest.bundle} hooks/current/$HOOK_FILE
        settings $settingsSha
    """.trimIndent()

    fun toJson(): String = JsonObject(
        mapOf(
            "config" to place.config,
            "spool" to place.spool,
            "state" to place.state,
            "home" to userHome,
            "manifest" to manifest.text,
            "signers" to signers.text,
            "settings" to settingsSha,
        ).mapValues { JsonPrimitive(it.value) },
    ).toString()

    companion object {
        /** The record that [toJson] wrote, or null when the store holds something else. */
        fun parse(json: String): HookRecord? {
            val fields = (if (isJson(json)) Json.parseToJsonElement(json) as? JsonObject else null).orEmpty()
            val names = listOf("config", "spool", "state", "home")
            val paths = names.mapNotNull { fields[it].string() }.filter(::isPlainPath)
            val manifest = fields["manifest"].string()?.let(HostManifest::parse)
            val signers = fields["signers"].string()?.let(SignerFile::parse)
            val settings = fields["settings"].string()
            val whole = paths.size == names.size && signers != null && settings != null
            return if (manifest == null || !whole) {
                null
            } else {
                val (config, spool, state, home) = paths
                HookRecord(HookPlace(config, spool, state), home, manifest, signers, settings)
            }
        }
    }
}
