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
 *  - any other class or file facade (`...Kt`, which is how top-level and extension functions compile) with a method
 *    that takes a [FamiliarDatabase] as any parameter, first or not: `fun FamiliarDatabase.add()`, `fun add(id, db)`,
 *    or an `object` method. A file facade is also a store when a function takes a [SqlDriver].
 * An operation is a public method, or an `internal` one (Kotlin compiles it to a public method named `name$module`),
 * reported under its source name; in a class that is not a store by its constructor only the methods that take the
 * database count. Compiler-generated methods (`$default`, accessors, lambdas) are synthetic: skipped.
 */
internal object StoreDiscovery {
    private val databaseTypes = setOf(FamiliarDatabase::class.java, SqlDriver::class.java)

    fun isStore(type: Class<*>): Boolean =
        builtOnDatabase(type) || type.declaredMethods.any { reachesDatabase(type, it) }

    fun operations(type: Class<*>): List<String> = type.declaredMethods
        .filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
        .filter { builtOnDatabase(type) || reachesDatabase(type, it) }
        .map { "${type.simpleName}.${it.name.substringBefore('$')}" }
        .distinct()

    private fun builtOnDatabase(type: Class<*>): Boolean =
        !isDataClass(type) && type.declaredConstructors.any { c -> c.parameterTypes.any { it in databaseTypes } }

    /** A data class only holds values, such as an open driver in a result; it runs no statement of its own. */
    private fun isDataClass(type: Class<*>): Boolean =
        type.declaredMethods.any { it.name == "copy" } && type.declaredMethods.any { it.name == "component1" }

    private fun reachesDatabase(type: Class<*>, method: Method): Boolean {
        val visible = Modifier.isPublic(method.modifiers) && !method.isSynthetic
        val reached = if (type.simpleName.endsWith("Kt")) databaseTypes else setOf(FamiliarDatabase::class.java)
        return visible && method.parameterTypes.any { it in reached }
    }
}
