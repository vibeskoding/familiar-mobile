package com.vibeskoding.familiar.core.compose

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MentionSearchTest {
    private fun entries(vararg lines: String) = lines.mapNotNull(MentionEntry::of)

    private fun found(query: String, vararg lines: String) = searchMentions(entries(*lines), query).map { it.path }

    @Test
    fun readsFilesAndFolders() {
        assertEquals(MentionEntry("src/a b.kt", isFolder = false), MentionEntry.of("./src/a b.kt"))
        assertEquals(MentionEntry("src/日本", isFolder = true), MentionEntry.of("./src/日本/"))
        for (line in listOf("", ".", "./", "./a\u001Bb", "./a\tb")) assertNull(MentionEntry.of(line), line)
    }

    @Test
    fun neverOffersASecret() {
        for (line in listOf("./.env", "./conf/.env.local", "./id_ed25519", "./certs/server.pem", "./.env/readme.md")) {
            assertNull(MentionEntry.of(line), line)
        }
        val harmless = found("env", "./environment.ts", "./.env.example")
        assertEquals(listOf("environment.ts", ".env.example"), harmless)
    }

    @Test
    fun putsTheBestMatchFirst() {
        val lines = arrayOf("./deep/er/main.kt", "./main.kt", "./domain.kt", "./main/x.txt", "./m/a/i/n.txt", "./z.md")
        val expected = listOf("main.kt", "deep/er/main.kt", "domain.kt", "main/x.txt", "m/a/i/n.txt")
        assertEquals(expected, found(" MAIN ", *lines))
        assertEquals(emptyList(), found("zzz", *lines))
    }

    @Test
    fun showsVisibleAndNearFirstWithoutAQuery() {
        assertEquals(
            listOf("src", "a.txt", "src/b.txt", ".github"),
            found("", "./.github/", "./src/b.txt", "./a.txt", "./src/"),
        )
    }

    @Test
    fun aHugeListGivesOneScreenOfRows() {
        val many = List(100_000) { MentionEntry("folder/file$it.txt", isFolder = false) }
        assertEquals(MENTIONS_SHOWN, searchMentions(many, "file").size)
        assertEquals(listOf("folder/file99999.txt"), searchMentions(many, "file99999").map { it.path })
    }
}
