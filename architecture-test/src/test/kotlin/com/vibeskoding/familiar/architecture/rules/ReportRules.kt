package com.vibeskoding.familiar.architecture.rules

import com.lemonappdev.konsist.api.container.KoScope
import com.vibeskoding.familiar.architecture.support.ProjectSources
import com.vibeskoding.familiar.architecture.support.Violation

/** The record of problems takes values of its closed catalogue only, so it cannot carry the person's work (DEC-178). */
internal object ReportRules {
    private const val RECORDER = "ProblemRecorder"
    private val catalogue = setOf("ProblemCode", "ProblemState", "ProblemReason", "ReportAction")

    fun recorderTakesCatalogueValuesOnly(scope: KoScope): List<Violation> =
        scope.interfaces().filter { it.name == RECORDER }.flatMap { recorder ->
            recorder.functions().flatMap { function ->
                function.parameters.filter { it.type.name.removeSuffix("?") !in catalogue }.map { parameter ->
                    Violation(
                        "reports",
                        ProjectSources.relative(recorder.path),
                        "$RECORDER.${function.name} takes '${parameter.name}: ${parameter.type.name}', " +
                            "which is no value of the catalogue",
                    )
                }
            }
        }
}
