package com.vibeskoding.familiar.core.format

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TextFilterTest {
    @Test
    fun everyWordMustAppearInAnyOrderAndCase() {
        assertTrue(TextFilter("APP main").matches("src/main/App.kt"))
        assertTrue(TextFilter("app release").matches("App.kt", "the release build"))
        assertFalse(TextFilter("app test").matches("src/main/App.kt", null))
        assertFalse(TextFilter("app").matches())
    }

    @Test
    fun anEmptyQueryMatchesEverything() {
        listOf("", "  ", "\t\n").forEach { assertTrue(TextFilter(it).matches("x"), "'$it'") }
        assertTrue(TextFilter("").matches(null))
    }

    @Test
    fun otherScriptsMatchAndSpecialCharactersAreTakenAsTheyAre() {
        assertTrue(TextFilter("ÄRGER").matches("ärger im code"))
        assertTrue(TextFilter("عمل").matches("ملف عمل"))
        assertFalse(TextFilter(".*").matches("anything"))
        assertTrue(TextFilter("[a").matches("list[a]"))
    }
}
