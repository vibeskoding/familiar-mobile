package com.vibeskoding.familiar.architecture.rules

import com.lemonappdev.konsist.api.container.KoScope
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.Violation

/** The layers of the engineering standard (CLAUDE.md section 1) and the packages that belong to each. */
internal enum class Layer(val prefix: String) {
    Domain("com.vibeskoding.familiar.core"),
    Ports("com.vibeskoding.familiar.host"),
    AdapterLibrary("com.vibeskoding.familiar.adapter"),
    DesignSystem("com.vibeskoding.familiar.ui.system"),
    Ui("com.vibeskoding.familiar.app.ui"),
    Presentation("com.vibeskoding.familiar.app.presentation"),
    Data("com.vibeskoding.familiar.app.data"),
    AppAdapter("com.vibeskoding.familiar.app.adapter"),

    /** The composition root: `MainActivity`, `Application` and the wiring. It may use every layer. */
    Root("com.vibeskoding.familiar.app"),
}

/** Dependency direction: UI -> presentation -> domain; data and adapters implement what the inner layers define. */
internal object LayerRules {
    private val allowed: Map<Layer, Set<Layer>> = mapOf(
        Layer.Domain to setOf(Layer.Domain),
        Layer.Ports to setOf(Layer.Ports, Layer.Domain),
        Layer.AdapterLibrary to setOf(Layer.AdapterLibrary, Layer.Ports, Layer.Domain),
        Layer.DesignSystem to setOf(Layer.DesignSystem, Layer.Domain),
        Layer.Ui to setOf(Layer.Ui, Layer.DesignSystem, Layer.Presentation, Layer.Domain),
        Layer.Presentation to setOf(Layer.Presentation, Layer.Ports, Layer.Domain),
        Layer.Data to setOf(Layer.Data, Layer.Ports, Layer.Domain),
        Layer.AppAdapter to setOf(Layer.AppAdapter, Layer.Ports, Layer.Domain),
        Layer.Root to Layer.entries.toSet(),
    )

    /** A feature module holds its own screens, state holders, data and adapters, and the wiring of them. */
    private val featureLayers = setOf(Layer.Ui, Layer.Presentation, Layer.Data, Layer.AppAdapter, Layer.Root)

    /** The layers a module may contain; `shared-*` and the design system can never hold app layers. */
    private val moduleLayers: Map<String, Set<Layer>> = mapOf(
        "shared-core" to setOf(Layer.Domain),
        "shared-host" to setOf(Layer.Ports),
        "adapter-claudecode" to setOf(Layer.AdapterLibrary),
        "shared-fakes" to setOf(Layer.Ports),
        "ui-system" to setOf(Layer.DesignSystem),
        "ui-render" to setOf(Layer.DesignSystem),
        "feature-api" to setOf(Layer.Root),
        "feature-computers" to featureLayers,
        "feature-approvals" to featureLayers,
        "feature-sessions" to featureLayers,
        "feature-chat" to featureLayers,
        "feature-composer" to featureLayers,
        "feature-terminal" to featureLayers,
        "feature-files" to featureLayers,
        "feature-settings" to featureLayers,
        "androidApp" to setOf(Layer.Ui, Layer.Presentation, Layer.Data, Layer.AppAdapter, Layer.Root),
    )

    private const val FAMILIAR = "com.vibeskoding.familiar"
    private const val FEATURE_PREFIX = "feature-"

    /** The layer of a package or imported name; the longest matching prefix wins. */
    fun layerOf(name: String): Layer? = Layer.entries
        .filter { name == it.prefix || name.startsWith(it.prefix + ".") }
        .maxByOrNull { it.prefix.length }

    /** O(f * i) for f files with i imports each: one prefix lookup per import. */
    fun check(scope: KoScope): List<Violation> = scope.files.flatMap { file ->
        val where = ProjectSources.relative(file.path)
        val module = ProjectSources.moduleOf(file.path)
        val own = file.packagee?.name?.let(::layerOf)
        when {
            own == null -> listOf(
                Violation("layers", where, "package '${file.packagee?.name}' is outside the layer map"),
            )

            module !in moduleLayers -> listOf(
                Violation("layers", where, "module $module has no entry in the layer rules"),
            )

            own !in moduleLayers.getValue(module) ->
                listOf(Violation("layers", where, "layer $own does not belong in module $module"))

            else -> file.imports.map { it.name }.filter { it.startsWith("$FAMILIAR.") }.mapNotNull { target ->
                if (mayImport(own, module, target)) {
                    null
                } else {
                    Violation("layers", where, "$own must not import ${layerOf(target)} ($target)")
                }
            }
        }
    }

    /**
     * Whether a file of layer [own] in [module] may import [target]. Android puts the `R` class of a feature into the
     * package of its wiring, so a screen may import that one class of its own module and nothing else from there.
     */
    fun mayImport(own: Layer, module: String, target: String): Boolean {
        val layer = layerOf(target)
        return layer == null || layer in allowed.getValue(own) || (own == Layer.Ui && target == ownResources(module))
    }

    /** The `R` class of a feature module, or null for a module that is not a feature. */
    private fun ownResources(module: String): String? = module.removePrefix(FEATURE_PREFIX)
        .takeIf { it != module }
        ?.let { "${Layer.Root.prefix}.$it.R" }

    private val platformPrefixes = listOf("java.", "javax.", "android.", "androidx.", "dalvik.", "sun.")
    private val sharedModules = setOf("shared-core", "shared-host", "shared-fakes", "adapter-claudecode")

    /** Where a shared module keeps the platform's half of an `expect` declaration (CLAUDE.md, section 1). */
    private const val JVM_SOURCES = "/src/jvmMain/"

    /** The shared modules are Kotlin Multiplatform code: no JVM or Android import (the compiler enforces it too). */
    fun platformImports(scope: KoScope): List<Violation> = scope.files
        .filter { ProjectSources.moduleOf(it.path) in sharedModules && JVM_SOURCES !in it.path }
        .flatMap { file ->
            file.imports.filter { import -> platformPrefixes.any { import.name.startsWith(it) } }.map {
                Violation("layers", ProjectSources.relative(file.path), "platform import ${it.name} in a shared module")
            }
        }
}
