package com.vibeskoding.familiar.architecture.support

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.container.KoScope
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.name

/** One violation of one rule, shown in the failure message of the test that found it. */
internal data class Violation(val rule: String, val location: String, val detail: String) {
    override fun toString(): String = "[$rule] $location: $detail"
}

/** Where the sources are. The Gradle test task passes the root and, for a gate self-test, the seed name. */
internal object ProjectSources {
    const val SEED_DIRECTORY = "gate-seeds"
    private const val SELF_MODULE = "architecture-test"
    private const val SEED_MODULE_INDEX = 2 // gate-seeds/<seed>/<module>
    private const val FIXTURE_MODULE_INDEX = 5 // architecture-test/src/test/fixtures/clean/<module>
    val root: Path = Path.of(
        requireNotNull(System.getProperty("familiar.projectRoot")) { "familiar.projectRoot is not set" },
    )
    val seed: String? = System.getProperty("familiar.seed")?.takeIf { it.isNotBlank() }

    /** Modules whose sources the rules read; `architecture-test` itself is excluded. */
    val modules: List<String> = listOf("shared-core", "shared-host", "adapter-claudecode", "ui-system", "androidApp")

    /** Production source directories of [module]: every `src/<set>` that is not a test source set. */
    private fun productionDirectories(module: String): List<Path> {
        val src = root.resolve(module).resolve("src")
        if (!src.isDirectory()) return emptyList()
        return Files.list(src).use { stream ->
            stream.filter { it.isDirectory() && !isTestSet(it.name) }.toList()
        }
    }

    private fun isTestSet(name: String): Boolean = name == "test" || name == "androidTest" || name.endsWith("Test")

    private fun seedDirectories(): List<Path> {
        val seedRoot = seed?.let { root.resolve(SEED_DIRECTORY).resolve(it) } ?: return emptyList()
        return modules.map(seedRoot::resolve).filter { it.isDirectory() }
    }

    /** The module a path belongs to; a seeded or fixture file belongs to the module named in its path. */
    fun moduleOf(path: String): String {
        val relative = root.relativize(Path.of(path)).toString().replace('\\', '/')
        val parts = relative.split('/')
        return when (parts.first()) {
            SEED_DIRECTORY -> parts[SEED_MODULE_INDEX]
            SELF_MODULE -> parts[FIXTURE_MODULE_INDEX]
            else -> parts.first()
        }
    }

    fun relative(path: String): String = root.relativize(Path.of(path)).toString().replace('\\', '/')

    /** Konsist scope over all production sources, plus the seeded violation when one is active. */
    fun production(): KoScope = scopeOf(modules.flatMap(::productionDirectories) + seedDirectories())

    /** Konsist scope over exactly the given directory, for the rule self-tests. */
    fun scopeOf(directories: List<Path>): KoScope =
        Konsist.scopeFromExternalDirectories(directories.filter { it.isDirectory() }.map { it.toString() })

    /** Every file under the `res` directory of each module that has one. */
    fun resourceFiles(): List<Path> = modules.flatMap { module ->
        val res = root.resolve(module).resolve("src").resolve("main").resolve("res")
        if (res.isDirectory()) {
            Files.walk(res).use { walk -> walk.filter { !it.isDirectory() }.toList() }
        } else {
            emptyList()
        }
    }
}
