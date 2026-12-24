package com.vibeskoding.familiar.architecture

import com.lemonappdev.konsist.api.container.KoScope
import com.vibeskoding.familiar.architecture.rules.DesignRules
import com.vibeskoding.familiar.architecture.rules.HygieneRules
import com.vibeskoding.familiar.architecture.rules.IdentifierRules
import com.vibeskoding.familiar.architecture.rules.Layer
import com.vibeskoding.familiar.architecture.rules.LayerRules
import com.vibeskoding.familiar.architecture.rules.PatternRules
import com.vibeskoding.familiar.architecture.rules.ReportRules
import com.vibeskoding.familiar.architecture.rules.SettingsRules
import com.vibeskoding.familiar.architecture.support.KotlinLexer
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.StarShapeDetector
import com.vibeskoding.familiar.architecture.support.Violation
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * True and false positives of every rule, independent of the real sources: each seeded violation under
 * `gate-seeds/` must
 * be found by its rule, and the clean fixtures under `src/test/fixtures/clean/` must pass every rule.
 */
class RuleSelfTest {
    private fun seed(name: String): KoScope = ProjectSources.scopeOf(
        ProjectSources.modules.map { ProjectSources.root.resolve("gate-seeds").resolve(name).resolve(it) },
    )

    private fun seedFile(code: String, pkg: String = "com.vibeskoding.familiar.ui.system.seed"): Path {
        val base = ProjectSources.root.resolve("architecture-test/build/self-test").also(Files::createDirectories)
        val dir = Files.createDirectories(Files.createTempDirectory(base, "snippet").resolve("ui-system"))
        Files.writeString(dir.resolve("Snippet.kt"), listOf("package $pkg", "", code, "").joinToString("\n"))
        return dir
    }

    private val clean: KoScope = ProjectSources.scopeOf(
        listOf("shared-core", "ui-system").map {
            ProjectSources.root.resolve(
                "architecture-test/src/test/fixtures/clean",
            ).resolve(it)
        },
    )

    private fun assertFound(violations: List<Violation>, expected: String) = assertTrue(
        violations.any { expected in it.detail },
        "expected a violation containing '$expected', got $violations",
    )

    @Test
    fun layerInversionIsFound() = assertFound(
        LayerRules.check(seed("layer-inversion")),
        "Domain must not import DesignSystem",
    )

    @Test
    fun aScreenMayImportOnlyTheResourcesOfItsOwnFeature() {
        val app = "com.vibeskoding.familiar.app"
        assertTrue(LayerRules.mayImport(Layer.Ui, "feature-chat", "$app.chat.R"))
        val refused = listOf(
            Triple(Layer.Ui, "feature-chat", "$app.files.R"),
            Triple(Layer.Ui, "feature-chat", "$app.chat.ChatWiring"),
            Triple(Layer.Ui, "feature-chat", "$app.chat.Rows"),
            Triple(Layer.Ui, "feature-chat", "$app.chat.R.string"),
            Triple(Layer.Ui, "androidApp", "$app.androidApp.R"),
            Triple(Layer.Presentation, "feature-chat", "$app.chat.R"),
            Triple(Layer.Data, "feature-chat", "$app.chat.R"),
        )
        refused.forEach { (own, module, target) ->
            assertFalse(LayerRules.mayImport(own, module, target), "$own of $module imports $target")
        }
    }

    @Test
    fun platformImportsAreFound() {
        assertFound(LayerRules.platformImports(seed("java-import")), "platform import java.util.UUID")
        assertFound(LayerRules.platformImports(seed("android-import")), "platform import android.util.Log")
    }

    @Test
    fun patternViolationsAreFound() {
        assertFound(
            PatternRules.fsmStatesAreSealed(seed("fsm-not-sealed")),
            "SeededOpenState implements FsmState but is not sealed",
        )
        assertFound(PatternRules.errorTypesAreSealed(seed("error-not-sealed")), "SeededDiskError must be sealed")
        assertFound(
            PatternRules.injectionIsManual(seed("di-framework-import")),
            "DI framework import org.koin.core.Koin",
        )
        assertFound(PatternRules.injectionIsManual(seed("global-mutable-state")), "holds mutable state 'current'")
        assertFound(
            PatternRules.repositoriesHaveTheirLayer(seed("repository-wrong-layer")),
            "SeededSessionRepository must live in the data layer",
        )
        assertFound(
            PatternRules.repositoriesHaveTheirLayer(seed("repository-wrong-layer")),
            "SeededProfileStore must live in the data layer",
        )
    }

    @Test
    fun anAgentNameInAnIdentifierOrCopyIsFound() {
        assertFound(IdentifierRules.declarations(seed("agent-identifier")), "ClaudeSessionHelper")
        assertFound(IdentifierRules.copyOnlyInAdapter(seed("agent-copy")), "string literal names an agent")
        assertFound(
            IdentifierRules.modulesAndResources(listOf("shared-claude"), emptyList()),
            "module name names an agent",
        )
    }

    @Test
    fun hygieneViolationsAreFound() {
        assertFound(HygieneRules.commentedOutCode(seed("commented-out-code")), "commented-out code")
        assertFound(HygieneRules.suppressionsHaveReasons(seed("suppression-without-reason")), "suppression without")
    }

    @Test
    fun designViolationsAreFound() {
        assertFound(DesignRules.noVisualValuesOutsideTheme(seed("hardcoded-colour")), "colour value outside the theme")
        assertFound(
            DesignRules.noVisualValuesOutsideTheme(seed("hardcoded-length")),
            "length or text size outside the theme",
        )
        assertFound(
            DesignRules.noVisualValuesOutsideTheme(seed("hardcoded-duration")),
            "duration or animation outside the theme",
        )
        assertFound(
            DesignRules.menuRowsHaveIcons(seed("menu-row-without-icon")),
            "SeededMenuItem has no non-null 'icon'",
        )
        assertFound(
            DesignRules.sizesComeThroughTheTheme(seed("size-outside-theme")),
            "size read outside the theme",
        )
        assertFound(DesignRules.brandGuard(seed("terracotta"), emptyList()), "#D97757")
        assertFound(DesignRules.brandGuard(seed("sparkle-glyph"), emptyList()), "spark or star glyph")
    }

    @Test
    fun everyKindOfHardCodedVisualValueIsFoundOutsideTheTheme() {
        val kinds = mapOf(
            "colour value" to listOf("Color(0xFF123456)", "Color(red = 1f)", "Color.Red", "0xFF112233"),
            "length or text size" to listOf("16.dp", "1.5f.sp", "2.em", "Dp(16f)", "gap.dp"),
            "duration or animation" to listOf(
                "tween(300)",
                "spring()",
                "300.milliseconds",
                "delay(300)",
                "durationMillis = 300",
            ),
        )
        for ((kind, snippets) in kinds) {
            for (snippet in snippets) {
                val seeded = ProjectSources.scopeOf(listOf(seedFile("val v = $snippet")))
                assertFound(DesignRules.noVisualValuesOutsideTheme(seeded), kind)
            }
        }
    }

    @Test
    fun theThemePackageMayProduceVisualValuesAndNeutralValuesAreAlwaysAllowed() {
        val theme = ProjectSources.scopeOf(
            listOf(seedFile("val v = 16.dp", "com.vibeskoding.familiar.ui.system.theme")),
        )
        assertEquals(emptyList(), DesignRules.noVisualValuesOutsideTheme(theme))
        val neutral = ProjectSources.scopeOf(
            listOf(seedFile("val a = Color.Transparent\nval b = 0.dp\nval c = delay(0)")),
        )
        assertEquals(1, DesignRules.noVisualValuesOutsideTheme(neutral).size)
        assertFound(DesignRules.noVisualValuesOutsideTheme(neutral), "length or text size")
    }

    @Test
    fun templateCodeInsideAStringStaysVisibleToTheRules() {
        val source = Files.readString(
            ProjectSources.root.resolve("architecture-test/src/test/fixtures/lexer/templates.txt"),
        )
        val lexed = KotlinLexer.lex(source)
        assertTrue("16.dp" in lexed.code && "Color(1)" in lexed.code, lexed.code)
        assertTrue("padding" !in lexed.code && "px" !in lexed.code, lexed.code)
        assertEquals(listOf("padding  px", "a  b"), lexed.strings.map { it.text })
        val seeded = ProjectSources.scopeOf(listOf(seedFile(source.lines().first())))
        assertFound(DesignRules.noVisualValuesOutsideTheme(seeded), "length or text size")
    }

    @Test
    fun starIconsAreFoundByNameAndByPath() {
        val fixtures = ProjectSources.root.resolve("architecture-test/src/test/fixtures/icons")
        val star = fixtures.resolve("ic_folder_special.xml")
        val plain = fixtures.resolve("ic_plain_folder.xml")
        val byName = DesignRules.brandGuard(clean, listOf(star))
        assertFound(byName, "icon file 'ic_folder_special' is a spark or star shape")
        assertFound(byName, "path data draws a spark or star shape")
        assertEquals(emptyList(), DesignRules.brandGuard(clean, listOf(plain)))
        assertFound(
            DesignRules.brandGuard(seed("star-icon-path"), ProjectSources.resourceFilesOf("star-icon-path")),
            "path data draws",
        )
        assertFound(
            DesignRules.brandGuard(clean, emptyList(), ProjectSources.iconListsOf("star-icon-name")),
            "icon name 'folder_special'",
        )
        val deniedNames = listOf(
            "grade",
            "kid_star",
            "award_star",
            "hotel_class",
            "editor_choice",
            "stars",
            "auto_awesome",
            "flare",
        )
        for (name in deniedNames) {
            val path = fixtures.resolve("ic_$name.xml")
            assertFound(DesignRules.brandGuard(clean, listOf(path)), "spark or star shape")
        }
        assertEquals(
            emptyList(),
            DesignRules.brandGuard(
                clean,
                listOf(fixtures.resolve("ic_folder_open.xml"), fixtures.resolve("ic_stop.xml")),
            ),
        )
    }

    @Test
    fun theStarDetectorTellsStarsFromOtherPolygons() {
        val fivePointStar = "m508-301 88-61 87 61-33-106 87-73H631l-35-104-36 104H454l87 73-33 106Z"
        val fourPointSpark = "M0 -10 L2 -2 L10 0 L2 2 L0 10 L-2 2 L-10 0 L-2 -2 Z"
        val square = "M0 0 H10 V10 H0 Z"
        val decagon = "M10 0 L8.09 5.88 L3.09 9.51 L-3.09 9.51 L-8.09 5.88 L-10 0 " +
            "L-8.09 -5.88 L-3.09 -9.51 L3.09 -9.51 L8.09 -5.88 Z"
        assertEquals(true, StarShapeDetector.containsStar(fivePointStar))
        assertEquals(true, StarShapeDetector.containsStar(fourPointSpark))
        assertEquals(true, StarShapeDetector.containsStar("M0 0 H10 V10 H0 Z $fivePointStar"))
        assertEquals(false, StarShapeDetector.containsStar(square))
        assertEquals(false, StarShapeDetector.containsStar(decagon))
        assertEquals(false, StarShapeDetector.containsStar("M0 0 C5 5 10 5 10 0 Z"))
        assertEquals(false, StarShapeDetector.containsStar(""))
    }

    @Test
    fun everyStarFixtureIsClassifiedAsItsNameSays() {
        val fixtures = ProjectSources.root.resolve("architecture-test/src/test/fixtures/stars")
        val files = Files.list(fixtures).use { it.toList() }.sortedBy { it.name }
        assertTrue(files.size >= 12, "fixtures found: ${files.map { it.name }}")
        for (file in files) {
            val findings = DesignRules.brandGuard(clean, listOf(file))
            val isStar = findings.any { "path data draws" in it.detail }
            assertEquals(file.name.startsWith("positive-"), isStar, "${file.name}: $findings")
        }
    }

    @Test
    fun cleanFixturesPassEveryRule() {
        val all = LayerRules.check(clean) + LayerRules.platformImports(clean) + PatternRules.fsmStatesAreSealed(clean) +
            PatternRules.errorTypesAreSealed(clean) + PatternRules.injectionIsManual(clean) +
            PatternRules.repositoriesHaveTheirLayer(clean) + IdentifierRules.declarations(clean) +
            IdentifierRules.copyOnlyInAdapter(clean) + HygieneRules.commentedOutCode(clean) +
            HygieneRules.suppressionsHaveReasons(clean) + DesignRules.noVisualValuesOutsideTheme(clean) +
            DesignRules.menuRowsHaveIcons(clean) + DesignRules.brandGuard(clean, emptyList())
        assertEquals(emptyList(), all)
    }

    @Test
    fun proseCommentsAreNotCommentedOutCode() {
        val prose = listOf(
            "the host sends a reply (see the contract)",
            "if the host closes the channel, stop reading",
            "returns the value; never null",
            "reason: the file is the token table",
            "O(n) time, O(1) space",
        )
        prose.forEach { assertEquals(false, HygieneRules.looksLikeCode(it), it) }
        listOf("val doubled = count * 2", "println(doubled)", "if (x > 1) {", "total += item.price").forEach {
            assertEquals(true, HygieneRules.looksLikeCode(it), it)
        }
    }

    @Test
    fun theRealScopeCoversEveryModule() {
        val modulesWithFiles = ProjectSources.production().files.map { ProjectSources.moduleOf(it.path) }.toSet()
        assertEquals(ProjectSources.modules.toSet(), modulesWithFiles)
    }

    private fun settingsScope(shown: String, reader: String): KoScope {
        val base = ProjectSources.root.resolve("architecture-test/build/self-test").also(Files::createDirectories)
        val root = Files.createTempDirectory(base, "settings")
        val head = listOf("package a", "", "import com.vibeskoding.familiar.core.settings.Settings", "")
        listOf("feature-settings/WiredSettings.kt" to shown, "feature-chat/Reader.kt" to reader).forEach { (at, code) ->
            val file = root.resolve(at).also { Files.createDirectories(it.parent) }
            Files.writeString(file, (head + code).joinToString("\n", postfix = "\n"))
        }
        return ProjectSources.scopeOf(listOf(root.resolve("feature-settings"), root.resolve("feature-chat")))
    }

    @Test
    fun aPreferenceWithoutAReaderAndAReaderWithoutASwitchAreFound() {
        val both = SettingsRules.shownExactlyWhenRead(
            settingsScope(shown = "val wired = setOf(Settings.theme)", reader = "val a = Settings.appLock"),
        )
        assertEquals(2, both.size, both.toString())
        val same = settingsScope(shown = "val wired = setOf(Settings.theme)", reader = "val a = Settings.theme")
        assertEquals(emptyList(), SettingsRules.shownExactlyWhenRead(same))
        val onlyDocumented = settingsScope(shown = "val wired = 0", reader = "/** See [Settings.theme]. */")
        assertEquals(emptyList(), SettingsRules.shownExactlyWhenRead(onlyDocumented))
    }

    @Test
    fun aRecorderThatTakesTextIsFound() {
        fun check(parameter: String) = ReportRules.recorderTakesCatalogueValuesOnly(
            ProjectSources.scopeOf(listOf(seedFile("interface ProblemRecorder { fun problem($parameter) }"))),
        ).size
        assertEquals(0, check("code: ProblemCode, state: ProblemState? = null"))
        assertEquals(1, check("code: ProblemCode, detail: String"))
        assertEquals(1, check("cause: Throwable?"))
    }
}
