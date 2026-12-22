import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import javax.inject.Inject

/** Copies NOTICE.md and the licence texts into one directory that ships as APK assets under `licenses/`. */
abstract class CopyLicences @Inject constructor(private val files: FileSystemOperations) : DefaultTask() {
    @get:InputFile
    abstract val notice: RegularFileProperty

    @get:InputDirectory
    abstract val licenceTexts: DirectoryProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun copy() {
        files.sync {
            from(notice)
            from(licenceTexts)
            into(output.dir("licenses"))
        }
    }
}
