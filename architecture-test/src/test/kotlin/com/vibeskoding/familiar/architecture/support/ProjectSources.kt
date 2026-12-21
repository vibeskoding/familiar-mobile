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
    val root: Path = Path.of(
        requireNotNull(System.getProperty("familiar.projectRoot")) { "familiar.projectRoot is not set" },
    )
    val seed: String? = System.getProperty("familiar.seed")?.takeIf { it.isNotBlank() }

    /** Modules whose sources the rules read: every Gradle module except `architecture-test` itself, from the build. */
    val modules: List<String> = requireNotNull(System.getProperty("familiar.modules")) { "familiar.modules is not set" }
        .split(',')
        .filter { it.isNotBlank() }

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

    /** The module a path belongs to; a seed, fixture or snippet path names its module as one of its segments. */
    fun moduleOf(path: String): String {
        val relative = root.relativize(Path.of(path)).toString().replace('\\', '/')
        val parts = relative.split('/')
        return if (parts.first() == SEED_DIRECTORY || parts.first() == SELF_MODULE) {
            parts.drop(1).first { it in modules }
        } else {
            parts.first()
        }
    }

    fun relative(path: String): String = root.relativize(Path.of(path)).toString().replace('\\', '/')

    /** Konsist scope over all production sources, plus the seeded violation when one is active. */
    fun production(): KoScope = scopeOf(modules.flatMap(::productionDirectories) + seedDirectories())

    /** Konsist scope over exactly the given directory, for the rule self-tests. */
    fun scopeOf(directories: List<Path>): KoScope =
        Konsist.scopeFromExternalDirectories(directories.filter { it.isDirectory() }.map { it.toString() })

    /** Every file under a `res` directory of any source set of the modules. */
    fun resourceFiles(): List<Path> = (
        modules.flatMap(::resourceDirectories) + seedDirectories().map {
            it.resolve(
                "res",
            )
        }
        )
        .filter { it.isDirectory() }
        .flatMap { res -> Files.walk(res).use { walk -> walk.filter { !it.isDirectory() }.toList() } }

    private fun resourceDirectories(module: String): List<Path> {
        val src = root.resolve(module).resolve("src")
        if (!src.isDirectory()) return emptyList()
        return Files.list(src).use { sets -> sets.toList() }.map { it.resolve("res") }
    }

    /** The icon list files in each module's `icons` directory, which name every vendored icon. */
    fun iconLists(): List<Path> = (
        modules.map { root.resolve(it).resolve("icons") } +
            seedDirectories().map {
                it.resolve(
                    "icons",
                )
            }
        )
        .filter { it.isDirectory() }
        .flatMap { dir -> Files.list(dir).use { files -> files.filter { it.name.endsWith(".txt") }.toList() } }

    /** Resource files of the seed [seed] only, for the rule self-tests. */
    fun resourceFilesOf(seed: String): List<Path> = modules.map {
        root.resolve(SEED_DIRECTORY).resolve(seed).resolve(it).resolve(
            "res",
        )
    }
        .filter { it.isDirectory() }
        .flatMap { res -> Files.walk(res).use { walk -> walk.filter { !it.isDirectory() }.toList() } }

    /** Icon list files of the seed [seed] only, for the rule self-tests. */
    fun iconListsOf(seed: String): List<Path> = modules.map {
        root.resolve(SEED_DIRECTORY).resolve(seed).resolve(it).resolve(
            "icons",
        )
    }
        .filter { it.isDirectory() }
        .flatMap { dir -> Files.list(dir).use { files -> files.filter { it.name.endsWith(".txt") }.toList() } }
}
