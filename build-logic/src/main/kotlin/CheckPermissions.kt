import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

/** Every tag with which a manifest can ask for a permission. */
private val REQUEST_TAGS = listOf("uses-permission", "uses-permission-sdk-23")

/**
 * Compares the permissions of the merged release manifest with `config/permissions/allowed.txt` (TE-74): one line
 * `permission<tab>why` for each. A permission that a library brings along counts like our own. A line that nothing asks
 * for is fine: the packages land one after the other.
 */
abstract class CheckPermissions : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val allowed: RegularFileProperty

    @TaskAction
    fun check() {
        val rows = allowed.get().asFile.readLines().filterNot { it.isBlank() || it.startsWith("#") }
        val unexplained = rows.filter { it.substringAfter('\t', "").isBlank() }.map { "$it: the reason is missing" }
        val unlisted = (requested() - rows.map { it.substringBefore('\t') }.toSet())
            .map { "$it is asked for but not on the list" }
        val problems = unexplained + unlisted
        if (problems.isNotEmpty()) {
            throw GradleException("config/permissions/allowed.txt:\n" + problems.sorted().joinToString("\n") { "  $it" })
        }
    }

    private fun requested(): Set<String> {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val manifest = factory.newDocumentBuilder().parse(mergedManifest.get().asFile).documentElement
        return REQUEST_TAGS.flatMap { tag ->
            val nodes = manifest.getElementsByTagName(tag)
            (0 until nodes.length).map { (nodes.item(it) as Element).getAttributeNS(ANDROID_NAMESPACE, "name") }
        }.toSet()
    }
}
