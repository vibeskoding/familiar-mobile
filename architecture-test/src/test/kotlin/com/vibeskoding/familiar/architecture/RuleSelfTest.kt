package com.vibeskoding.familiar.architecture

import com.lemonappdev.konsist.api.container.KoScope
import com.vibeskoding.familiar.architecture.rules.DesignRules
import com.vibeskoding.familiar.architecture.rules.HygieneRules
import com.vibeskoding.familiar.architecture.rules.IdentifierRules
import com.vibeskoding.familiar.architecture.rules.LayerRules
import com.vibeskoding.familiar.architecture.rules.PatternRules
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.Violation
import kotlin.test.Test
import kotlin.test.assertEquals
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
        assertFound(DesignRules.noLiteralVisualValues(seed("hardcoded-colour")), "literal colour")
        assertFound(DesignRules.noLiteralVisualValues(seed("hardcoded-length")), "literal length")
        assertFound(DesignRules.noLiteralVisualValues(seed("hardcoded-duration")), "literal duration")
        assertFound(
            DesignRules.menuRowsHaveIcons(seed("menu-row-without-icon")),
            "SeededMenuItem has no non-null 'icon'",
        )
        assertFound(DesignRules.brandGuard(seed("terracotta"), emptyList()), "#D97757")
        assertFound(DesignRules.brandGuard(seed("sparkle-glyph"), emptyList()), "spark or star glyph")
        val sparkleIcon = ProjectSources.root.resolve("ui-system/src/main/res/drawable/ic_auto_awesome.xml")
        assertFound(DesignRules.brandGuard(clean, listOf(sparkleIcon)), "spark or star shape")
    }

    @Test
    fun cleanFixturesPassEveryRule() {
        val all = LayerRules.check(clean) + LayerRules.platformImports(clean) + PatternRules.fsmStatesAreSealed(clean) +
            PatternRules.errorTypesAreSealed(clean) + PatternRules.injectionIsManual(clean) +
            PatternRules.repositoriesHaveTheirLayer(clean) + IdentifierRules.declarations(clean) +
            IdentifierRules.copyOnlyInAdapter(clean) + HygieneRules.commentedOutCode(clean) +
            HygieneRules.suppressionsHaveReasons(clean) + DesignRules.noLiteralVisualValues(clean) +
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
}
