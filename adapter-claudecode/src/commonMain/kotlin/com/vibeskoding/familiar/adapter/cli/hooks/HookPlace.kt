package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.core.approval.ANSWER_WAIT_MINUTES
import com.vibeskoding.familiar.core.approval.CardEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive

/** The file name of the hook in its bundle, in the app and on the computer. */
public const val HOOK_FILE: String = "familiar-hook"

/**
 * Where the hook files of one computer are. Every path is absolute, without links and free of control characters: they
 * were resolved once at install and are written into the settings entries (DEC-52).
 */
internal data class HookPlace(val config: String, val spool: String, val state: String) {
    val home: String get() = "$config/familiar"
    val settings: String get() = "$config/settings.json"
    val signers: String get() = "$home/allowed_signers"
    val manifest: String get() = "$home/host.json"
    val backups: String get() = "$home/backup"
    val events: String get() = "$state/events.jsonl"

    fun bundle(sha: String): String = "$home/hooks/$sha"

    fun request(id: String): String = "$spool/payload/$id"

    fun decision(id: String): String = "$spool/decision/$id"

    fun cancel(id: String): String = "$spool/cancel/$id"
}

/** The settings entries of the hook for one computer. They are the only thing that makes the hook run. */
internal class HookEntries(private val place: HookPlace, private val hostId: String, private val userHome: String) {
    private val hook = "${place.home}/hooks/current/$HOOK_FILE"

    val all: List<SettingsEntry> =
        listOf(entry(REQUEST_EVENT, """"timeout":$REQUEST_TIMEOUT_S""")) +
            STATE_EVENTS.map { entry(it, """"async":true,"timeout":$STATE_TIMEOUT_S""") } +
            denyRules().map { SettingsEntry(DENY_LIST, JsonPrimitive(it).toString()) }

    private fun entry(event: String, limits: String): SettingsEntry {
        val arguments = listOf(
            "-i", "/bin/sh", hook, event, place.spool, place.state, place.home, hostId, WAIT_S.toString(),
        ).joinToString(",") { JsonPrimitive(it).toString() }
        val command = """{"type":"command","command":"/usr/bin/env","args":[$arguments],$limits}"""
        return SettingsEntry(listOf("hooks", event), """{"hooks":[$command]}""")
    }

    /** Keeps an agent's own tools away from our files (DEC-122): the absolute form, and the form below the home. */
    private fun denyRules(): List<String> {
        val below = place.home.removePrefix("$userHome/").takeIf { it != place.home }
        return listOfNotNull("Edit(/${place.home}/**)", below?.let { "Edit(~/$it/**)" })
    }

    /** Whether a value in the settings is ours, also when another tool wrote it anew or it is an old one. */
    fun isOurs(list: List<String>, json: String): Boolean = when (list.first()) {
        "hooks" -> "\"$hook\"" in json || JsonPrimitive(hook).toString() in json
        else -> list == DENY_LIST && denyRules().any { JsonPrimitive(it).toString() == json }
    }

    /** True when [settings] has exactly our entries, however spaced, and does not turn hooks off. */
    fun areIn(settings: String): Boolean {
        val found = SettingsText.ours(settings, ::isOurs)?.map { it.list to canonical(it.json) }
        val off = JsonNode.of(settings)?.child("disableAllHooks")?.value(settings) == "true"
        return !off && found?.size == all.size && found.toSet() == all.map { it.list to canonical(it.json) }.toSet()
    }

    /** [json] without its spacing, so that a file another tool wrote anew still counts as unchanged. */
    private fun canonical(json: String) = Json.parseToJsonElement(json)

    companion object {
        const val REQUEST_EVENT = "PermissionRequest"

        private const val SECONDS_PER_MINUTE = 60

        /** How long a request waits for the phone (architecture section 5.3); the computer's dialog shows meanwhile. */
        const val WAIT_S = ANSWER_WAIT_MINUTES * SECONDS_PER_MINUTE

        /** The hook counts five short sleeps a second and each takes a little longer; it should still end by itself. */
        private const val REQUEST_TIMEOUT_S = WAIT_S + SECONDS_PER_MINUTE
        private const val STATE_TIMEOUT_S = 10
        private val DENY_LIST = listOf("permissions", "deny")

        /** After these no request of the turn can be open. Only an interruption says that nobody answered. */
        val TURN_ENDS = mapOf(
            "Stop" to CardEvent.Ended,
            "StopFailure" to CardEvent.Ended,
            "Interrupt" to CardEvent.TurnEnded,
            "SessionEnd" to CardEvent.TurnEnded,
        )

        /** With these a call of a tool is over. */
        val CALL_ENDS = listOf("PostToolUse", "PostToolUseFailure", "PermissionDenied")

        /** Events that say what became of a request or a session; their hooks never wait. */
        val STATE_EVENTS = CALL_ENDS +
            listOf("SessionStart", "SessionEnd", "Stop", "StopFailure", "Interrupt", "Notification")
    }
}
