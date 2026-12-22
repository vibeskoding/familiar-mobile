package com.vibeskoding.familiar.adapter.cli.conformance

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ManifestVerifierTest {
    private val files = mapOf(
        "cases/a.json" to """{"x":1}""",
        "cases/b.json" to """{"y":2}""",
        "fixtures/deep/f.txt" to "fixture",
    )
    private val host = InMemoryHost.withManifest(files)

    @Test
    fun anUntouchedCorpusPasses() {
        val report = host.verifyManifest()
        assertTrue(report.ok, report.toString())
    }

    @Test
    fun aChangedCaseFileFails() {
        val report = host.with("cases/a.json", """{"x":2}""").verifyManifest()
        assertEquals(listOf("cases/a.json"), report.changed)
        assertFalse(report.ok)
    }

    @Test
    fun aChangedFixtureFails() {
        val report = host.with("fixtures/deep/f.txt", "fixture ").verifyManifest()
        assertEquals(listOf("fixtures/deep/f.txt"), report.changed)
        assertFalse(report.ok)
    }

    @Test
    fun aMissingFileFails() {
        val report = host.with("cases/b.json", null).verifyManifest()
        assertEquals(listOf("cases/b.json"), report.missing)
        assertFalse(report.ok)
    }

    @Test
    fun anUnlistedFileFails() {
        val report = host.with("fixtures/extra.json", "{}").verifyManifest()
        assertEquals(listOf("fixtures/extra.json"), report.unlisted)
        assertFalse(report.ok)
    }

    @Test
    fun aManifestWithAForgedCorpusDigestFails() {
        val forged = host.text("MANIFEST.json").replace(Regex(""""corpusSha256":"[^"]*""""), """"corpusSha256":"00"""")
        val report = host.with("MANIFEST.json", forged).verifyManifest()
        assertFalse(report.digestOk)
        assertFalse(report.ok)
    }

    @Test
    fun aManifestWithAForgedFileHashFailsEvenWhenTheFileIsUntouched() {
        val forged = host.text("MANIFEST.json").replace(host.hashOf("cases/a.json"), "h0-0")
        val report = host.with("MANIFEST.json", forged).verifyManifest()
        assertEquals(listOf("cases/a.json"), report.changed)
        assertFalse(report.ok)
    }

    @Test
    fun filesOutsideTheCoveredFoldersAreNotRequired() {
        assertTrue(host.with("README.md", "text").verifyManifest().ok)
    }

    @Test
    fun anUnsupportedOrMalformedManifestIsACorpusError() {
        val bad = listOf(
            "{}",
            """{"schema":2,"algorithm":"sha256","files":[],"corpusSha256":"x"}""",
            """{"schema":1,"algorithm":"md5","files":[],"corpusSha256":"x"}""",
            """{"schema":1,"algorithm":"sha256","files":[{"path":"cases/a.json"}],"corpusSha256":"x"}""",
            """{"schema":1,"algorithm":"sha256","files":[{"path":"../x","sha256":"h"}],"corpusSha256":"x"}""",
            "[",
        )
        for (text in bad) assertFailsWith<CorpusException>(text) { host.with("MANIFEST.json", text).verifyManifest() }
    }

    @Test
    fun aManifestThatListsAPathTwiceIsACorpusError() {
        val manifest = host.text("MANIFEST.json")
        val entry = """{"path":"cases/a.json","sha256":"${host.hashOf("cases/a.json")}"}"""
        val doubled = manifest.replace(entry, "$entry,$entry")
        assertTrue(doubled != manifest, "the test must have doubled an entry")
        assertFailsWith<CorpusException> { host.with("MANIFEST.json", doubled).verifyManifest() }
    }

    @Test
    fun aMissingManifestIsACorpusError() {
        assertFailsWith<CorpusException> { host.with("MANIFEST.json", null).verifyManifest() }
    }
}
