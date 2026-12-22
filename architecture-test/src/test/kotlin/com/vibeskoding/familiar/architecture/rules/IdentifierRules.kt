package com.vibeskoding.familiar.architecture.rules

import com.lemonappdev.konsist.api.container.KoScope
import com.vibeskoding.familiar.architecture.support.KotlinLexer
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.Violation
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * TE-03: no agent name in a module, package, class or resource id, and user-visible copy that names the agent lives
 * only
 * in the adapter module (LC-29).
 */
internal object IdentifierRules {
    /** Agent and vendor names, lower case; matched inside identifiers regardless of case. */
    val forbidden: List<String> = listOf("claude", "anthropic", "codex", "gemini", "copilot", "openai", "chatgpt")

    /** The one module that may name the agent in copy, and the only directory name that does. */
    const val ADAPTER_MODULE = "adapter-claudecode"

    private val resourceName = Regex("""name\s*=\s*"([^"]+)"|@\+?id/([A-Za-z0-9_]+)""")

    private fun hit(identifier: String): String? = forbidden.firstOrNull { identifier.contains(it, ignoreCase = true) }

    /** Package, file, type, function and property names of all production sources. O(d) for d declarations. */
    fun declarations(scope: KoScope): List<Violation> {
        val declared = scope.classesAndInterfacesAndObjects().map { it.path to it.name } +
            scope.functions().map { it.path to it.name } +
            scope.properties().map { it.path to it.name } +
            scope.files.flatMap { file -> listOfNotNull(file.packagee?.name, file.name).map { file.path to it } }
        return declared.mapNotNull { (path, name) ->
            hit(name)?.let { Violation("identifiers", ProjectSources.relative(path), "'$name' names an agent ('$it')") }
        }
    }

    /** Module directory names and resource file and value names. */
    fun modulesAndResources(modules: List<String>, resources: List<Path>): List<Violation> {
        val moduleHits = modules.filter { it != ADAPTER_MODULE }.mapNotNull { module ->
            hit(module)?.let { Violation("identifiers", module, "module name names an agent ('$it')") }
        }
        val resourceHits = resources.flatMap { file ->
            val where = ProjectSources.relative(file.toString())
            val fileHit = hit(file.name)?.let {
                listOf(
                    Violation("identifiers", where, "resource file '${file.name}' names an agent"),
                )
            }.orEmpty()
            val text = if (file.name.endsWith(".xml")) Files.readString(file) else ""
            fileHit + resourceName.findAll(text).mapNotNull { match ->
                val id = match.groupValues.drop(1).first { it.isNotEmpty() }
                hit(id)?.let { Violation("identifiers", where, "resource id '$id' names an agent") }
            }
        }
        return moduleHits + resourceHits
    }

    /** String literals outside the adapter module must not name an agent: that copy comes from the adapter. */
    fun copyOnlyInAdapter(scope: KoScope): List<Violation> = scope.files
        .filter { ProjectSources.moduleOf(it.path) != ADAPTER_MODULE }
        .flatMap { file ->
            KotlinLexer.lex(file.text).strings.mapNotNull { literal ->
                hit(literal.text)?.let {
                    Violation(
                        "identifiers",
                        "${ProjectSources.relative(file.path)}:${literal.line}",
                        "string literal names an agent ('$it'); copy belongs to the adapter",
                    )
                }
            }
        }
}
