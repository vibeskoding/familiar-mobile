package com.vibeskoding.familiar.architecture.rules

import com.lemonappdev.konsist.api.container.KoScope
import com.vibeskoding.familiar.architecture.support.KotlinLexer
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.Violation
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/** TE-05 and TE-165: tokens only in Compose code, the brand guard, and an icon for every menu-like row. */
internal object DesignRules {
    /** Modules that draw UI; their sources must take every colour, size and duration from the tokens. */
    val composeModules: Set<String> = setOf("ui-system", "androidApp")

    private val literalColour = Regex("""\bColor\(\s*(0[xX][0-9A-Fa-f_]+|[0-9])""")
    private val hexLiteral = Regex("""\b0[xX][0-9A-Fa-f]{6,8}\b""")
    private val namedColour = Regex(
        """\bColor\.(Red|Green|Blue|Black|White|Gray|DarkGray|LightGray|Yellow|Cyan|Magenta)\b""",
    )
    private val literalLength = Regex("""\b(?!0\b)\d+(\.\d+)?f?\.(dp|sp)\b""")
    private val literalDuration = Regex("""\b(durationMillis|delayMillis)\s*=\s*(?!0\b)\d+""")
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
    private val sparkleIconNames = Regex("(?i)(auto_awesome|spark|asterisk|flare|stars?_|_stars?|^star|new_releases)")

    private fun scan(scope: KoScope, pattern: Regex, message: String): List<Violation> = scope.files
        .filter { ProjectSources.moduleOf(it.path) in composeModules }
        .flatMap { file ->
            val code = KotlinLexer.lex(file.text).code
            pattern.findAll(code).map { match ->
                val line = code.substring(0, match.range.first).count { it == '\n' } + 1
                Violation("tokens", "${ProjectSources.relative(file.path)}:$line", "$message: '${match.value.trim()}'")
            }.toList()
        }

    /** A Compose source never writes a colour, a dp/sp length or a duration as a literal. */
    fun noLiteralVisualValues(scope: KoScope): List<Violation> =
        scan(scope, literalColour, "literal colour") + scan(scope, hexLiteral, "hex colour literal") +
            scan(scope, namedColour, "named colour constant") + scan(scope, literalLength, "literal length") +
            scan(scope, literalDuration, "literal duration")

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

    /** The brand guard: no terracotta `#D97757`, no spark or star glyph or icon, in sources and resources. */
    fun brandGuard(scope: KoScope, resources: List<Path>): List<Violation> {
        val inSources = scope.files.flatMap { file ->
            val where = ProjectSources.relative(file.path)
            brandHits(file.text, where)
        }
        val inResources = resources.flatMap { file ->
            val where = ProjectSources.relative(file.toString())
            val iconName = sparkleIconNames.find(file.name)?.let {
                listOf(
                    Violation("brand", where, "icon name '${file.name}' is a spark or star shape"),
                )
            }.orEmpty()
            iconName +
                if (file.name.endsWith(".xml") &&
                    Files.exists(file)
                ) {
                    brandHits(Files.readString(file), where)
                } else {
                    emptyList()
                }
        }
        return inSources + inResources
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
