package com.vibeskoding.familiar.app.data.state

import com.vibeskoding.familiar.app.data.store.LocalStore
import com.vibeskoding.familiar.app.data.store.support.TestStore
import com.vibeskoding.familiar.core.result.Outcome
import com.vibeskoding.familiar.core.result.getOrNull
import com.vibeskoding.familiar.core.settings.SwitchSetting
import com.vibeskoding.familiar.core.settings.TextSetting
import com.vibeskoding.familiar.host.repository.RepositoryError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SqlPhoneStateTest {
    private val opened = TestStore.inMemory()
    private val dispatcher = UnconfinedTestDispatcher()
    private val state = SqlPhoneState(LocalStore(dispatcher) { Outcome.Success(opened.database) })
    private val settings = StoredSettings(state)
    private val broken = SqlPhoneState(LocalStore(dispatcher) { Outcome.Failure(newerFile) })

    @AfterTest
    fun close() = opened.close()

    @Test
    fun aWriteReplacesAddsAndRemovesInItsNamespaceOnly() = runTest(dispatcher) {
        state.write("chat", mapOf("a" to "1", "b" to ""))
        state.write("files", mapOf("a" to "other"))
        state.write("chat", mapOf("a" to null, "b" to "🚀 عمل", "gone" to null))
        assertEquals(mapOf("b" to "🚀 عمل"), read("chat"))
        assertEquals(mapOf("a" to "other"), read("files"))
        assertEquals(emptyMap(), read("nobody"))
    }

    @Test
    fun aCollectorSeesTheChangesOfItsNamespaceAndNoOther() = runTest(dispatcher) {
        val seen = collect { state.entries("chat").toList(it) }
        state.write("files", mapOf("x" to "1"))
        state.write("chat", mapOf("a" to "1"))
        assertEquals(listOf(emptyMap(), mapOf("a" to "1")), seen.map { it.getOrNull() })
    }

    @Test
    fun everyEntryIsReadAroundTheSizeOfAPage() = runTest(dispatcher) {
        listOf(199, 200, 201, 401).forEach { count ->
            val written = (1..count).associate { "k$it" to "v$it" }
            state.write("n$count", written)
            assertEquals(written, read("n$count"), "$count entries")
        }
    }

    @Test
    fun aValueOfSeveralMegabytesComesBackWhole() = runTest(dispatcher) {
        val long = "é".repeat(3_000_000)
        state.write("composer", mapOf("draft" to long))
        assertEquals(long, read("composer")?.get("draft"))
    }

    @Test
    fun aStoreThatCannotOpenIsAFailureAndNotACrash() = runTest(dispatcher) {
        assertEquals(Outcome.Failure(newerFile), broken.write("chat", mapOf("a" to "1")))
        assertEquals(Outcome.Failure(newerFile), broken.entries("chat").first())
        assertEquals("system", StoredSettings(broken).observe(theme).first())
    }

    @Test
    fun aSettingStartsAtItsDefaultAndFollowsEveryChange() = runTest(dispatcher) {
        val seen = collect { settings.observe(sound).toList(it) }
        settings.set(sound, false)
        settings.set(theme, "dark")
        settings.set(sound, false)
        settings.reset(sound)
        assertEquals(listOf(true, false, true), seen)
        assertEquals("dark", settings.observe(theme).first())
    }

    @Test
    fun aStoredValueThatIsNoSwitchFallsBackToTheDefault() = runTest(dispatcher) {
        listOf("", "TRUE", "1", "yes").forEach { stored ->
            state.write(StoredSettings.NAMESPACE, mapOf(sound.key to stored))
            assertEquals(true, settings.observe(sound).first(), "stored as '$stored'")
        }
    }

    private suspend fun read(namespace: String): Map<String, String>? = state.entries(namespace).first().getOrNull()

    private fun <T> TestScope.collect(into: suspend (MutableList<T>) -> Unit): List<T> =
        mutableListOf<T>().also { seen -> backgroundScope.launch(dispatcher) { into(seen) } }

    private companion object {
        val newerFile = RepositoryError.Unavailable("written by version 9")
        val sound = SwitchSetting("sound", default = true)
        val theme = TextSetting("theme", default = "system")
    }
}
