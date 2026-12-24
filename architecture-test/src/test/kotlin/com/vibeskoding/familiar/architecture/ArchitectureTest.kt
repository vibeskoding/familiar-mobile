package com.vibeskoding.familiar.architecture

import com.vibeskoding.familiar.architecture.rules.DesignRules
import com.vibeskoding.familiar.architecture.rules.HygieneRules
import com.vibeskoding.familiar.architecture.rules.IdentifierRules
import com.vibeskoding.familiar.architecture.rules.LayerRules
import com.vibeskoding.familiar.architecture.rules.PatternRules
import com.vibeskoding.familiar.architecture.rules.ReportRules
import com.vibeskoding.familiar.architecture.rules.SettingsRules
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.Violation
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The architecture test (TE-02, TE-03, TE-05, TE-121, TE-165 and the custom rules of TE-119) over the real sources of
 * every module. A failure lists every violation; a gate self-test adds a seeded one (`-PseedViolation=<name>`).
 */
class ArchitectureTest {
    private val scope = ProjectSources.production()

    private fun assertNone(violations: List<Violation>) =
        assertTrue(violations.isEmpty(), "\n" + violations.joinToString("\n"))

    @Test
    fun layersOnlyDependInward() = assertNone(LayerRules.check(scope))

    @Test
    fun commonCodeImportsNoPlatformApi() = assertNone(LayerRules.platformImports(scope))

    @Test
    fun theSkeletonOfEveryPatternIsPresent() = assertNone(PatternRules.skeletonPresent(scope))

    @Test
    fun fsmStatesAreSealed() = assertNone(PatternRules.fsmStatesAreSealed(scope))

    @Test
    fun errorTypesAreSealed() = assertNone(PatternRules.errorTypesAreSealed(scope))

    @Test
    fun injectionIsByConstructor() = assertNone(PatternRules.injectionIsManual(scope))

    @Test
    fun repositoryImplementationsLiveInTheDataLayer() = assertNone(PatternRules.repositoriesHaveTheirLayer(scope))

    @Test
    fun noIdentifierNamesAnAgent() = assertNone(
        IdentifierRules.declarations(scope) +
            IdentifierRules.modulesAndResources(ProjectSources.modules, ProjectSources.resourceFiles()),
    )

    @Test
    fun agentCopyLivesOnlyInTheAdapter() = assertNone(IdentifierRules.copyOnlyInAdapter(scope))

    @Test
    fun noCommentedOutCode() = assertNone(HygieneRules.commentedOutCode(scope))

    @Test
    fun everySuppressionStatesItsReason() = assertNone(HygieneRules.suppressionsHaveReasons(scope))

    @Test
    fun visualValuesComeOnlyFromTheThemePackage() = assertNone(DesignRules.noVisualValuesOutsideTheme(scope))

    @Test
    fun sizesAreReadFromTheTheme() = assertNone(DesignRules.sizesComeThroughTheTheme(scope))

    @Test
    fun everyMenuRowHasAnIcon() = assertNone(DesignRules.menuRowsHaveIcons(scope))

    @Test
    fun brandGuardRejectsTerracottaAndSparkles() =
        assertNone(DesignRules.brandGuard(scope, ProjectSources.resourceFiles(), ProjectSources.iconLists()))

    @Test
    fun aPreferenceIsShownExactlyWhenSomethingReadsIt() = assertNone(SettingsRules.shownExactlyWhenRead(scope))

    @Test
    fun theProblemRecorderTakesNoText() = assertNone(ReportRules.recorderTakesCatalogueValuesOnly(scope))
}
