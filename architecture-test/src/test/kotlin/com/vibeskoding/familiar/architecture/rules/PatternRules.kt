package com.vibeskoding.familiar.architecture.rules

import com.lemonappdev.konsist.api.container.KoScope
import com.lemonappdev.konsist.api.declaration.KoClassDeclaration
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.Violation

/** Rules that keep the standard design patterns recognisable (TE-121, plan section 3.2). */
internal object PatternRules {
    private const val CORE = "com.vibeskoding.familiar.core"
    private const val HOST = "com.vibeskoding.familiar.host"
    private val REPOSITORY_PORTS = listOf("Repository", "ReadRepository")
    private val serviceLocatorImports = listOf(
        "dagger.",
        "javax.inject.",
        "jakarta.inject.",
        "org.koin.",
        "org.kodein.",
        "toothpick.",
    )

    /** Where each pattern's types live: package, kind and name. */
    internal data class Expected(val pkg: String, val kind: String, val name: String)

    val skeleton: List<Expected> = listOf(
        Expected("$CORE.result", "interface", "Outcome"),
        Expected("$CORE.fsm", "interface", "FsmState"),
        Expected("$CORE.fsm", "class", "StateMachine"),
        Expected("$CORE.registry", "class", "StrategyRegistry"),
        Expected("$HOST.repository", "interface", "Repository"),
        Expected("$HOST.repository", "interface", "ReadRepository"),
    )

    /** Each pattern of the skeleton exists in its package. */
    fun skeletonPresent(scope: KoScope): List<Violation> = skeleton.mapNotNull { expected ->
        val found = when (expected.kind) {
            "interface" -> scope.interfaces().any { it.name == expected.name && it.packagee?.name == expected.pkg }
            else -> scope.classes().any { it.name == expected.name && it.packagee?.name == expected.pkg }
        }
        if (found) null else Violation("patterns", expected.pkg, "missing ${expected.kind} ${expected.name}")
    }

    /** Every root of an FSM state hierarchy is sealed, so a `when` over it is exhaustive without `else`. */
    fun fsmStatesAreSealed(scope: KoScope): List<Violation> {
        val classes = scope.classes().filter { it.hasParentWithName("FsmState") && !it.hasSealedModifier }
        val interfaces = scope.interfaces().filter { it.hasParentWithName("FsmState") && !it.hasSealedModifier }
        return (classes.map { it.path to it.name } + interfaces.map { it.path to it.name }).map { (path, name) ->
            Violation("patterns", ProjectSources.relative(path), "$name implements FsmState but is not sealed")
        }
    }

    /** A type called `*Error` is a sealed hierarchy root (typed errors), unless it is a member of one. */
    fun errorTypesAreSealed(scope: KoScope): List<Violation> {
        val classes = scope.classes(includeNested = false).filter { it.name.endsWith("Error") && !it.hasSealedModifier }
        val interfaces = scope.interfaces(includeNested = false).filter {
            it.name.endsWith("Error") &&
                !it.hasSealedModifier
        }
        return (classes.map { it.path to it.name } + interfaces.map { it.path to it.name }).map { (path, name) ->
            Violation("patterns", ProjectSources.relative(path), "$name must be sealed (typed errors)")
        }
    }

    /** Constructor injection only: no DI framework import and no mutable global state in an `object`. */
    fun injectionIsManual(scope: KoScope): List<Violation> {
        val imports = scope.files.flatMap { file ->
            file.imports.filter { import -> serviceLocatorImports.any { import.name.startsWith(it) } }
                .map {
                    Violation(
                        "patterns",
                        ProjectSources.relative(file.path),
                        "DI framework import ${it.name}; manual DI is the baseline",
                    )
                }
        }
        val state = scope.objects().filter { !it.hasCompanionModifier }.flatMap { obj ->
            obj.properties().filter { it.isVar || it.hasLateinitModifier }.map {
                Violation(
                    "patterns",
                    ProjectSources.relative(obj.path),
                    "object ${obj.name} holds mutable state '${it.name}'",
                )
            }
        }
        return imports + state
    }

    /**
     * A repository implementation lives in the data layer. It is found by its supertype (`Repository`,
     * `ReadRepository`),
     * so a `ProfileStore : Repository<...>` is caught as well as a class whose name ends with `Repository`.
     */
    fun repositoriesHaveTheirLayer(scope: KoScope): List<Violation> {
        val classes = scope.classes().filter {
            it.name.endsWith("Repository") || implementsRepositoryPort(it)
        }
        return classes.mapNotNull { type ->
            val layer = type.packagee?.name?.let(LayerRules::layerOf)
            if (layer == Layer.Data) {
                null
            } else {
                Violation(
                    "patterns",
                    ProjectSources.relative(type.path),
                    "${type.name} must live in the data layer, not $layer",
                )
            }
        }
    }

    private fun implementsRepositoryPort(type: KoClassDeclaration): Boolean =
        type.parents().any { parent -> parent.name.substringBefore('<') in REPOSITORY_PORTS }
}
