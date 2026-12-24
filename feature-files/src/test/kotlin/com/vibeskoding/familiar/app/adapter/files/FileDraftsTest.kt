package com.vibeskoding.familiar.app.adapter.files

import com.vibeskoding.familiar.host.files.Draft
import com.vibeskoding.familiar.host.files.DraftKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private val DRAFT = Draft("line\n\u65E5\n", "abc", 5)

@OptIn(ExperimentalCoroutinesApi::class)
class FileDraftsTest {
    @TempDir
    lateinit var folder: File

    private val here = DraftKey(1, "/p/a.txt")
    private val there = DraftKey(2, "/p/a.txt")

    private fun TestScope.drafts() = FileDrafts(folder, UnconfinedTestDispatcher(testScheduler))

    private fun files() = folder.walk().filter { it.isFile }.map { it.name }.toList()

    @Test
    fun aDraftComesBackAsItWas() = runTest {
        drafts().keep(here, DRAFT)
        assertEquals(DRAFT, drafts().find(here))
        assertNull(drafts().find(there))
        assertNull(drafts().find(here.copy(path = "/p/b.txt")))
        drafts().drop(here)
        assertEquals(emptyList(), files())
    }

    @Test
    fun aDamagedDraftIsNotOffered() = runTest {
        drafts().keep(here, DRAFT)
        folder.walk().single { it.isFile }.writeText("abc")
        assertNull(drafts().find(here))
    }

    @Test
    fun aRemovedComputerTakesItsDraftsAlong() = runTest {
        val drafts = drafts()
        drafts.keepOnly(setOf(1, 2))
        listOf(here, there).forEach { drafts.keep(it, DRAFT) }
        drafts.dropAll(1)
        assertNull(drafts.find(here))
        assertEquals(DRAFT, drafts.find(there))
        drafts.keep(here, DRAFT)
        assertEquals(1, files().size)
    }

    @Test
    fun theStartDeletesWhatNobodyNeeds() = runTest {
        listOf(here, there).forEach { drafts().keep(it, DRAFT) }
        File(folder, "1/half.tmp").writeText("secret work")
        File(folder, "old-draft").writeText("text")
        drafts().keepOnly(setOf(1, 11))
        assertEquals(DRAFT, drafts().find(here))
        assertNull(drafts().find(there))
        assertEquals(1, files().size)
    }

    @Test
    fun aPhoneWithoutComputersKeepsNothing() = runTest {
        drafts().keep(here, DRAFT)
        drafts().keepOnly(emptySet())
        assertEquals(emptyList(), files())
    }

    @Test
    fun aSecretNameIsNeverKept() = runTest {
        listOf("/p/.env", "/p/id_rsa", "/p/server.key/a.txt").forEach { drafts().keep(DraftKey(1, it), DRAFT) }
        drafts().keep(DraftKey(1, "/p/.env.example"), DRAFT)
        assertEquals(1, files().size)
    }
}
