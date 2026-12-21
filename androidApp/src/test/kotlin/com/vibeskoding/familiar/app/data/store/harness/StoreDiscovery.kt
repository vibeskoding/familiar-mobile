package com.vibeskoding.familiar.app.data.store.harness

import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import java.lang.reflect.Modifier

/**
 * Finds the store classes and their operations by reflection, for the audit coverage test. A store is any class with a
 * constructor parameter of type [FamiliarDatabase], whatever else the constructor takes (a clock, a cap). An operation
 * is a public method, or an `internal` one (which Kotlin compiles to a public method named `name$module`), reported
 * under its source name. Compiler-generated methods (`$default`, accessors, lambdas) are synthetic and skipped.
 */
internal object StoreDiscovery {
    fun isStore(type: Class<*>): Boolean =
        type.declaredConstructors.any { constructor -> FamiliarDatabase::class.java in constructor.parameterTypes }

    fun operations(type: Class<*>): List<String> = type.declaredMethods
        .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
        .map { "${type.simpleName}.${it.name.substringBefore('$')}" }
        .distinct()
}
