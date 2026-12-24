import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File

/**
 * Checks each release APK (TE-74): its size against NFR-R7, its native libraries against the reviewed list
 * `config/native/allowed.txt`, and their alignment to memory pages of 16 KB, without which Android 15 and later may
 * refuse to load them. The sizes go to [report].
 */
abstract class CheckReleaseApks : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apks: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val allowed: RegularFileProperty

    /** The processor types of which each must have its own APK. */
    @get:Input
    abstract val processors: ListProperty<String>

    @get:Input
    abstract val maxBytes: Property<Long>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val files = apks.get().asFile.walk().filter { it.extension == "apk" }.sortedBy { it.name }.toList()
        report.get().asFile.writeText(files.joinToString("") { "${it.length()}\t${it.name}\n" })
        val missing = processors.get()
            .filter { type -> files.none { "-$type-" in it.name } }
            .map { "no release APK for $it" }
        val problems = missing + files.flatMap(::problemsOf)
        if (problems.isNotEmpty()) {
            throw GradleException("Release APKs:\n" + problems.joinToString("\n") { "  $it" })
        }
        files.forEach { logger.lifecycle("${it.length()} bytes ${it.name}") }
    }

    private fun problemsOf(apk: File): List<String> {
        val listed = allowed.get().asFile.readLines().filterNot { it.isBlank() || it.startsWith("#") }
            .map { it.substringBefore('\t') }.toSet()
        val libraries = ZipFileEntry.of(apk).filter { it.name.startsWith("lib/") && it.name.endsWith(".so") }
        val size = if (apk.length() > maxBytes.get()) {
            listOf("${apk.name}: ${apk.length()} bytes, at most ${maxBytes.get()} (NFR-R7)")
        } else {
            emptyList()
        }
        return size + libraries.flatMap { library ->
            listOfNotNull(
                "${library.name} is not in config/native/allowed.txt"
                    .takeIf { library.name.substringAfterLast('/') !in listed },
                "${library.name} is not aligned to 16 KB".takeIf { !library.isAlignedTo16Kb(apk) },
            ).map { "${apk.name}: $it" }
        }
    }
}
