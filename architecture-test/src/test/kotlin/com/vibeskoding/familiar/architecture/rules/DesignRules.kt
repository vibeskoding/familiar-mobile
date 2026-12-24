package com.vibeskoding.familiar.architecture.rules

import com.lemonappdev.konsist.api.container.KoScope
import com.vibeskoding.familiar.architecture.support.KotlinLexer
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.StarShapeDetector
import com.vibeskoding.familiar.architecture.support.Violation
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/** TE-05 and TE-165: tokens only in Compose code, the brand guard, and an icon for every menu-like row. */
internal object DesignRules {
    /** Modules that draw UI; their sources must take every colour, size and duration from the tokens. */
    val composeModules: Set<String> = setOf("ui-system", "androidApp")

    /** The one package that may turn token data into Compose colours, lengths and durations. */
    const val THEME_PACKAGE = "com.vibeskoding.familiar.ui.system.theme"

    private val colourValue = Regex(
        """\bColor\(|\b0[xX][0-9A-Fa-f]{6,8}\b|\bColor\.(?!Transparent\b|Unspecified\b)[A-Za-z]+""",
    )
    private val lengthValue = Regex("""\.(dp|sp|em)\b|\b(Dp|Sp)\(""")
    private val durationValue = Regex(
        """\b(tween|spring|keyframes|snap)\(|\.(milliseconds|seconds)\b""" +
            """|\b(durationMillis|delayMillis|delay)\s*[=(]\s*[1-9]""",
    )

    /** One of the two values of a size, picked by hand instead of through the theme. */
    private val densityPick = Regex("""\.(compact|normal)\b""")

    /** The modules that hold the size tables and turn them into what is drawn. */
    private val densityOwners = setOf("shared-core", "ui-system")

    private val menuLike = Regex(".*(MenuItem|SettingsRow|OptionRow|SheetAction)$")
    private const val FORBIDDEN_BRAND_HEX = "d97757"

    /** Spark, star and asterisk shapes are reserved by the trademark rule: dingbat stars, emoji stars and the like. */
    private val sparkleRanges: List<IntRange> = listOf(
        0x2605..0x2606,
        0x2726..0x273F,
        0x2747..0x274B,
        0x2B50..0x2B50,
        0x1F31F..0x1F320,
        0x2042..0x2042,
    )

    /**
     * Material Symbols whose artwork is a star, a spark or a starred badge, by name. The list is explicit because a
     * name check alone is not enough (`folder_special` is a folder with a five-point star); the path check catches
     * the rest.
     */
    private val starIconNames = Regex(
        "(?<![a-z])(folder_special|grade|kid_star|award_star|hotel_class|editor_choice|stars?|auto_awesome" +
            "(_[a-z]+)?|spark|sparkles?|asterisk|flare|new_releases|star_[a-z]+)(?![a-z])",
    )
    private val pathData = Regex("""android:pathData="([^"]*)"""")

    private fun scan(scope: KoScope, pattern: Regex, message: String): List<Violation> = scope.files
        .filter { ProjectSources.moduleOf(it.path) in composeModules }
        .filter { it.packagee?.name?.startsWith(THEME_PACKAGE) != true }
        .flatMap { file ->
            val code = KotlinLexer.lex(file.text).code
            pattern.findAll(code).map { match ->
                val line = code.substring(0, match.range.first).count { it == '\n' } + 1
                Violation("tokens", "${ProjectSources.relative(file.path)}:$line", "$message: '${match.value.trim()}'")
            }.toList()
        }

    /**
     * Allowlist: colours, lengths, text sizes and durations are produced only in the theme package, from the
     * token data.
     * Everywhere else in a Compose module, writing one is a violation, with a literal or with a variable.
     */
    fun noVisualValuesOutsideTheme(scope: KoScope): List<Violation> =
        scan(scope, colourValue, "colour value outside the theme package") +
            scan(scope, lengthValue, "length or text size outside the theme package") +
            scan(scope, durationValue, "duration or animation outside the theme package")

    /** A screen never picks a density itself: it reads a token, and the theme gives the size of the person's choice. */
    fun sizesComeThroughTheTheme(scope: KoScope): List<Violation> = scope.files
        .filter { ProjectSources.moduleOf(it.path) !in densityOwners }
        .flatMap { file ->
            val code = KotlinLexer.lex(file.text).code
            densityPick.findAll(code).map { match ->
                val line = code.substring(0, match.range.first).count { it == '\n' } + 1
                val place = "${ProjectSources.relative(file.path)}:$line"
                Violation("tokens", place, "size read outside the theme: '${match.value}'")
            }.toList()
        }

    /** A menu item, settings row, option row or sheet action takes a non-null `icon` (or an action that has one). */
    fun menuRowsHaveIcons(scope: KoScope): List<Violation> =
        scope.functions().filter { menuLike.matches(it.name) }.mapNotNull { function ->
            val ok =
                function.parameters.any { (it.name == "icon" || it.name == "action") && it.type.isNullable == false }
            if (ok) {
                null
            } else {
                Violation(
                    "tokens",
                    ProjectSources.relative(function.path),
                    "${function.name} has no non-null 'icon' or 'action' parameter",
                )
            }
        }

    /**
     * The brand guard: no terracotta `#D97757`, no spark or star glyph, and no star icon, in sources, resources and the
     * icon lists. Icons are checked by name and by the geometry of their path data.
     */
    fun brandGuard(scope: KoScope, resources: List<Path>, iconLists: List<Path> = emptyList()): List<Violation> {
        val inSources = scope.files.flatMap { brandHits(it.text, ProjectSources.relative(it.path)) }
        val inResources = resources.flatMap { file ->
            val where = ProjectSources.relative(file.toString())
            val xml = if (file.name.endsWith(".xml") && Files.exists(file)) Files.readString(file) else ""
            nameHits(file.name.removeSuffix(".xml"), where, "icon file") + brandHits(xml, where) + starPaths(xml, where)
        }
        val inLists = iconLists.filter(Files::exists).flatMap { list ->
            val where = ProjectSources.relative(list.toString())
            Files.readAllLines(list).map { it.substringBefore('#').trim() }.filter { it.isNotEmpty() }
                .flatMap { nameHits(it, where, "icon name") }
        }
        return inSources + inResources + inLists
    }

    private fun nameHits(name: String, where: String, what: String): List<Violation> =
        if (starIconNames.containsMatchIn(name)) {
            listOf(Violation("brand", where, "$what '$name' is a spark or star shape"))
        } else {
            emptyList()
        }

    private fun starPaths(xml: String, where: String): List<Violation> =
        if (pathData.findAll(xml).any { StarShapeDetector.containsStar(it.groupValues[1]) }) {
            listOf(Violation("brand", where, "path data draws a spark or star shape"))
        } else {
            emptyList()
        }

    private fun brandHits(text: String, where: String): List<Violation> {
        val hex = if (text.contains(FORBIDDEN_BRAND_HEX, ignoreCase = true)) {
            listOf(
                Violation("brand", where, "contains the forbidden colour #D97757"),
            )
        } else {
            emptyList()
        }
        val glyph = if (text.codePoints().anyMatch { cp -> sparkleRanges.any { cp in it } }) {
            listOf(
                Violation("brand", where, "contains a spark or star glyph"),
            )
        } else {
            emptyList()
        }
        return hex + glyph
    }
}
