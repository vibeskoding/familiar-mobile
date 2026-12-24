import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Licences a shipped library may have (CLAUDE.md section 7; ISC by the owner's decision of 2026-12-24). SPDX ids.
 * Only the owner adds one.
 */
private val ALLOWED_LICENCES = setOf("MIT", "BSD-2-Clause", "BSD-3-Clause", "Apache-2.0", "ISC")

/** Never shipped, whatever the licence: Google Play services, Firebase, crash and usage reporting (TE-122, LC-24). */
private val DENIED_GROUPS =
    listOf("com.google.android.gms", "com.google.firebase", "com.crashlytics", "io.sentry", "com.bugsnag", "com.mixpanel")

/**
 * Compares the libraries of the release APK with the register `legal/shipped-libraries.tsv` (TE-74, TE-122): one row
 * `group:name:version<tab>licence` for each. A new library, a new version, a licence that is not allowed and a row that
 * no longer ships each fail, so every change of the class path is looked at once. O(n) for n libraries.
 */
abstract class CheckShippedLibraries : DefaultTask() {
    /** `group:name:version` of every external library on the release class path. */
    @get:Input
    abstract val libraries: SetProperty<String>

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val register: RegularFileProperty

    @TaskAction
    fun check() {
        val shipped = libraries.get()
        val rows = register.get().asFile.readLines().filterNot { it.isBlank() || it.startsWith("#") }
        val licences = rows.associate { it.substringBefore('\t') to it.substringAfter('\t', "") }
        val problems = shipped.filter { isDenied(it) }.map { "$it is on the deny list" } +
            (shipped - licences.keys).map { "$it ships but is not in the register" } +
            (licences.keys - shipped).map { "$it is in the register but does not ship" } +
            licences.filterValues { !isAllowed(it) }.map { (library, licence) -> "$library: '$licence' is not allowed" }
        if (problems.isNotEmpty()) {
            throw GradleException("legal/shipped-libraries.tsv:\n" + problems.sorted().joinToString("\n") { "  $it" })
        }
    }

    /** `A AND B` means that both hold, for example for one copied class inside a library. */
    private fun isAllowed(licence: String): Boolean = licence.split(" AND ").all { it in ALLOWED_LICENCES }

    private fun isDenied(library: String): Boolean = DENIED_GROUPS.any { library.startsWith("$it:") || library.startsWith("$it.") }
}

/** Every external library below [root]; each component is visited once. */
fun externalLibraries(root: ResolvedComponentResult): Set<String> {
    val seen = mutableSetOf(root)
    val open = ArrayDeque(listOf(root))
    while (open.isNotEmpty()) {
        open.removeFirst().dependencies.filterIsInstance<ResolvedDependencyResult>().map { it.selected }.filter(seen::add)
            .let(open::addAll)
    }
    return seen.map { it.id }.filterIsInstance<ModuleComponentIdentifier>()
        .map { "${it.group}:${it.module}:${it.version}" }.toSortedSet()
}
