package com.vibeskoding.familiar.app

import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every language that the app offers has every text of every module (US-105.1). Lint finds a missing text only in a
 * module that has the language already, so a module without the language would pass there.
 */
class LanguagesTest {
    private val modules = File("..").listFiles().orEmpty().map { File(it, "src/main/res") }.filter(File::isDirectory)

    private val offered = elementsOf(File("src/main/res/xml/locales_config.xml"), "locale")
        .map { Locale.forLanguageTag(it.getAttribute("android:name")) }

    private fun elementsOf(file: File, tag: String): List<Element> {
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName(tag)
        return (0 until nodes.length).mapNotNull { nodes.item(it) as? Element }
    }

    /** The names of the texts in [folder] that a translator has to write. */
    private fun textsIn(folder: File): Set<String> = folder.listFiles { file -> file.extension == "xml" }.orEmpty()
        .flatMap { file -> listOf("string", "plurals", "string-array").flatMap { elementsOf(file, it) } }
        .filter { it.getAttribute("translatable") != "false" }
        .map { it.getAttribute("name") }
        .toSet()

    /** Android still names the folder of Indonesian after its old code. */
    private fun folderOf(language: Locale) = when (language.language) {
        "en" -> "values"
        "id", "in" -> "values-in"
        else -> "values-${language.language}"
    }

    @Test
    fun everyModuleHasEveryTextInEveryLanguage() {
        assertTrue(modules.any { textsIn(File(it, "values")).isNotEmpty() }, "no texts found")
        assertEquals(setOf("en", "id"), offered.map { it.toLanguageTag() }.toSet())
        val missing = modules.flatMap { module ->
            offered.flatMap { language ->
                (textsIn(File(module, "values")) - textsIn(File(module, folderOf(language))))
                    .map { "${module.path} ${language.toLanguageTag()}: $it" }
            }
        }
        assertEquals(emptyList(), missing)
    }
}
