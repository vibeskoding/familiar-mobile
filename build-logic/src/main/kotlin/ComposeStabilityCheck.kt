import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Fails when a screen-level composable has an unstable parameter (TE-119). A composable is screen-level when its name
 * ends with [screenSuffix]. The input is the Compose compiler's `*-composables.txt` report: one `fun Name(` header
 * followed by one line per parameter. A parameter line that starts with `stable`, `runtime` or `unused` is fine; a line
 * that starts with `unstable`, or with no stability word at all (how the compiler prints an unstable type), is not.
 * O(n) time over the report lines, O(1) extra space.
 */
abstract class ComposeStabilityCheck : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val reportsDirectory: DirectoryProperty

    @get:Input
    abstract val screenSuffix: Property<String>

    @TaskAction
    fun check() {
        val reports = reportsDirectory.get().asFile.walkTopDown().filter { it.name.endsWith("-composables.txt") }.toList()
        val suffix = screenSuffix.get()
        val findings = reports.flatMap { report -> unstableScreenParameters(report.readLines(), suffix, report.name) }
        if (findings.isNotEmpty()) {
            throw GradleException(
                "Unstable parameter on a screen-level composable (Compose stability gate):\n" + findings.joinToString("\n") { "  $it" },
            )
        }
    }

    private fun unstableScreenParameters(lines: List<String>, suffix: String, source: String): List<String> {
        val findings = mutableListOf<String>()
        var screen: String? = null
        for (line in lines) {
            val header = FUNCTION_HEADER.find(line)
            when {
                header != null -> screen = header.groupValues[1].substringAfterLast('.').takeIf { it.endsWith(suffix) }
                line.trim() == ")" -> screen = null
                screen != null && isUnstableParameter(line) -> findings += "$source: $screen has unstable parameter ${line.trim()}"
            }
        }
        return findings
    }

    private fun isUnstableParameter(line: String): Boolean {
        val text = line.trim()
        return line.startsWith("  ") && text.contains(":") && STABLE_WORDS.none { text.startsWith("$it ") }
    }

    private companion object {
        val FUNCTION_HEADER = Regex("""\bfun ([A-Za-z0-9_.]+)\(""")
        val STABLE_WORDS = listOf("stable", "runtime", "unused")
    }
}
