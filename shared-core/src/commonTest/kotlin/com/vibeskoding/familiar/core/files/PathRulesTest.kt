package com.vibeskoding.familiar.core.files

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PathRulesTest {
    private val rules = PathRules("/home/me/app", AgentPlaces(setOf("/home/me/.claude", "/opt/agent"), ".claude.json"))

    private fun assertAccess(expected: PathAccess, vararg paths: String) =
        paths.forEach { assertEquals(expected, rules.accessTo(it), it) }

    @Test
    fun secretsAreKnownByName() {
        listOf(".env", ".ENV", ".env.local", ".env.production", "id_rsa", "server.pem", "TLS.KEY", ".netrc")
            .forEach { assertTrue(isSecretName(it), it) }
    }

    @Test
    fun namesThatOnlyLookLikeSecretsAreNot() {
        listOf(".env.example", ".env.sample", "env", ".environment", "identity.txt", "monkey", "notes.claude.json")
            .forEach { assertFalse(isSecretName(it), it) }
    }

    @Test
    fun aProjectIsOpen() {
        assertAccess(PathAccess.Allowed, "/home/me/app", "/home/me/app/src/a.kt", "/home/me/app/.claude/settings.json")
        assertAccess(PathAccess.Allowed, "/home/me/app/notes.claude.json")
    }

    @Test
    fun everythingElseAsksFirst() {
        assertAccess(PathAccess.Outside, "/home/me", "/home/me/app2/a.kt", "/etc/hosts")
    }

    @Test
    fun theAgentsFolderIsClosedExceptItsAllowlist() {
        assertAccess(
            PathAccess.Protected,
            "/home/me/.claude",
            "/home/me/.claude/settings.json",
            "/home/me/.claude/a-file-of-a-later-version",
            "/home/me/.claude/trash/familiar-1/manifest.json",
            "/home/me/.claude/familiar/backup",
            "/home/me/.claude/familiar/backup/settings.1.json",
            "/home/me/.claude/familiar/Backup/settings.1.json",
            "/home/me/.Claude/settings.json",
            "/home/me/.claude/Projects/a.jsonl",
            "/home/me/.claude/projects2/a",
            "/opt/agent/history.jsonl",
        )
        assertAccess(
            PathAccess.Outside,
            "/home/me/.claude/projects/a/b.jsonl",
            "/home/me/.claude/familiar/host.json",
            "/home/me/.claude/familiar/backups.txt",
            "/opt/agent/projects/a.jsonl",
        )
    }

    @Test
    fun accountFilesAreClosedWhereverTheySit() {
        assertAccess(PathAccess.Protected, "/home/me/.claude.json", "/opt/agent/.claude.json")
        assertAccess(PathAccess.Protected, "/home/me/app/.claude.json")
        assertAccess(PathAccess.Protected, "/home/me/app/.env/values", "/home/me/app/.env")
    }

    @Test
    fun aProjectInsideTheAgentsFolderDoesNotOpenIt() {
        val inside = PathRules("/home/me/.claude", AgentPlaces(setOf("/home/me/.claude"), ".claude.json"))
        assertEquals(PathAccess.Protected, inside.accessTo("/home/me/.claude/settings.json"))
        assertEquals(PathAccess.Allowed, inside.accessTo("/home/me/.claude/projects/a.jsonl"))
    }

    @Test
    fun belowGivesTheRestOfThePath() {
        assertEquals("b/c", "/a/b/c".below("/a/"))
        assertEquals("", "/a".below("/a"))
        assertEquals("a", "/a".below("/"))
        assertNull("/ab".below("/a"))
    }

    @Test
    fun namesSortLikeAPersonWould() {
        val sorted = listOf("a", "A2", "a2b", "a010", "a10", "B", "file2", "file10", "file" + "9".repeat(40), "\u00e9")
        assertEquals(sorted, sorted.reversed().sortedWith(fileNameOrder))
    }
}
