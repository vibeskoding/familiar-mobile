package com.vibeskoding.familiar.adapter.cli.conformance

import kotlin.test.Test
import kotlin.test.assertEquals

/** The test adapter itself: an input it cannot read is a typed result, never a crash that hides the cause. */
class PortedTest {
    private fun parseAgents(text: String): Observation =
        Ported.functions.getValue("parseAgents")(listOf(Json.Str(text)))

    private fun stateOf(row: Json): Observation = Ported.functions.getValue("stateOf")(listOf(row))

    @Test
    fun aBareWordInTheHostOutputIsInvalidJsonNotACrash() {
        for (text in listOf("""[{"state":working}]""", "[NaN]", "[abc]", "abc", "[1,tru]", "[0x10]", "[01]")) {
            assertEquals(Observation.Error("invalid-json"), parseAgents(text), text)
        }
    }

    @Test
    fun numbersBooleansAndNullsKeepTheirTypes() {
        val expected = Json.Obj(mapOf("a" to Json.Num(1500.0), "b" to Json.Bool(false), "c" to Json.Null))
        assertEquals(
            Observation.Ok(Json.Arr(listOf(expected))),
            parseAgents("""[{"a":1.5e3,"b":false,"c":null},[1],7]"""),
        )
    }

    @Test
    fun theContinuedFieldCountsOnlyAsJsonTrue() {
        fun row(continued: Json) = Json.Obj(
            mapOf(
                "kind" to Json.Str("background"),
                "state" to Json.Str("stopped"),
                "rewoundTo" to Json.Str("x"),
                "continued" to continued,
            ),
        )
        assertEquals(Observation.Ok(Json.Str("rewound")), stateOf(row(Json.Bool(true))))
        for (wrong in listOf(Json.Bool(false), Json.Num(1.0), Json.Str("true"), Json.Null)) {
            assertEquals(Observation.Ok(Json.Str("stopped")), stateOf(row(wrong)), "$wrong")
        }
    }
}
