package com.vibeskoding.familiar.ui.system.icons

import kotlin.test.Test
import kotlin.test.assertEquals

class FileIconsTest {
    @Test
    fun knownExtensionsPickTheirFamily() {
        assertEquals(FileIconAsset.Markdown, FileIcons.forFile("README.md"))
        assertEquals(FileIconAsset.Typescript, FileIcons.forFile("app.tsx"))
        assertEquals(FileIconAsset.Javascript, FileIcons.forFile("index.mjs"))
        assertEquals(FileIconAsset.Json, FileIcons.forFile("package.json"))
        assertEquals(FileIconAsset.Yaml, FileIcons.forFile("ci.yml"))
        assertEquals(FileIconAsset.Image, FileIcons.forFile("photo.jpeg"))
        assertEquals(FileIconAsset.Console, FileIcons.forFile("run.sh"))
    }

    @Test
    fun matchingIgnoresCaseAndUsesTheLastExtension() {
        assertEquals(FileIconAsset.Pdf, FileIcons.forFile("REPORT.PDF"))
        assertEquals(FileIconAsset.Json, FileIcons.forFile("archive.tar.json"))
        assertEquals(FileIconAsset.File, FileIcons.forFile("archive.json.bak"))
    }

    @Test
    fun missingOrUnknownExtensionsGiveTheDefaultFile() {
        assertEquals(FileIconAsset.File, FileIcons.forFile(""))
        assertEquals(FileIconAsset.File, FileIcons.forFile("Makefile"))
        assertEquals(FileIconAsset.File, FileIcons.forFile("trailing."))
        assertEquals(FileIconAsset.File, FileIcons.forFile("notes.unknownext"))
    }

    @Test
    fun aLeadingDotIsAHiddenFileNotAnExtension() {
        assertEquals(FileIconAsset.File, FileIcons.forFile(".md"))
        assertEquals(FileIconAsset.Markdown, FileIcons.forFile(".hidden.md"))
    }

    @Test
    fun unicodeAndSpacesInTheNameDoNotMatter() {
        assertEquals(FileIconAsset.Markdown, FileIcons.forFile("catatan harian \u00E9.md"))
        assertEquals(FileIconAsset.File, FileIcons.forFile("\u202Emd.exe"))
    }
}
