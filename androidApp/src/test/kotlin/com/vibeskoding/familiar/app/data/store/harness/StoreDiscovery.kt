package com.vibeskoding.familiar.app.data.store.harness

import app.cash.sqldelight.db.SqlDriver
import com.vibeskoding.familiar.app.data.store.db.FamiliarDatabase
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/**
 * Finds the store classes and their operations by reflection, for the audit coverage test. Anything that can write
 * through the database counts as a store:
 *  - a class with a constructor parameter of type [FamiliarDatabase] or [SqlDriver], whatever else the constructor
 *    takes (a clock, a cap); a store built on the driver creates its own database object. A data class that merely
 *    holds one (such as an open result) is not a store;
 *  - a file facade (`...Kt`) with a top-level function whose first parameter is one of those two types, which is how
 *    an extension function such as `fun FamiliarDatabase.add()` compiles.
 * An operation is a public method, or an `internal` one (Kotlin compiles it to a public method named `name$module`),
 * reported under its source name. Compiler-generated methods (`$default`, accessors, lambdas) are synthetic: skipped.
 */
internal object StoreDiscovery {
    private val databaseTypes = setOf(FamiliarDatabase::class.java, SqlDriver::class.java)

    fun isStore(type: Class<*>): Boolean =
        (!isDataClass(type) && type.declaredConstructors.any { c -> c.parameterTypes.any { it in databaseTypes } }) ||
            (isFileFacade(type) && type.declaredMethods.any(::isExtensionOnDatabase))

    fun operations(type: Class<*>): List<String> = type.declaredMethods
        .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
        .filter { !isFileFacade(type) || isExtensionOnDatabase(it) }
        .map { "${type.simpleName}.${it.name.substringBefore('$')}" }
        .distinct()

    /** A data class only holds values, such as an open driver in a result; it runs no statement of its own. */
    private fun isDataClass(type: Class<*>): Boolean =
        type.declaredMethods.any { it.name == "copy" } && type.declaredMethods.any { it.name == "component1" }

    private fun isFileFacade(type: Class<*>): Boolean = type.simpleName.endsWith("Kt")

    private fun isExtensionOnDatabase(method: Method): Boolean =
        Modifier.isStatic(method.modifiers) && method.parameterTypes.firstOrNull() in databaseTypes
}
