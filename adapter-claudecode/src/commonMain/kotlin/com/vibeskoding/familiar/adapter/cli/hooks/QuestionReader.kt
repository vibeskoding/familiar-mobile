package com.vibeskoding.familiar.adapter.cli.hooks

import com.vibeskoding.familiar.adapter.cli.isTrue
import com.vibeskoding.familiar.adapter.cli.string
import com.vibeskoding.familiar.core.approval.AgentQuestion
import com.vibeskoding.familiar.core.approval.QuestionOption
import com.vibeskoding.familiar.core.approval.RequestContent
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** Reads the questions of a request. A form that a card cannot show and answer in full is left to the terminal. */
internal object QuestionReader {
    private val QUESTION_PARTS = setOf("question", "header", "options", "multiSelect")
    private val OPTION_PARTS = setOf("label", "description")

    /** The questions in [input], or null when one of them cannot be answered. O(size). */
    fun read(input: JsonObject): RequestContent.Questions? {
        val items = (input["questions"] as? JsonArray).orEmpty()
        val questions = items.mapNotNull(::questionOf)
        // The answers go back under the text of each question, so two equal texts cannot be answered apart.
        val apart = questions.distinctBy(AgentQuestion::text).size == items.size
        val complete = if (items.all(::isKnownQuestion)) setOf("questions") else emptySet()
        return if (questions.isNotEmpty() && apart) RequestContent.Questions(questions, complete) else null
    }

    /** True when the card draws every part of the question; a part of another name or type is not drawn. */
    private fun isKnownQuestion(item: JsonElement): Boolean {
        val fields = item as? JsonObject
        val options = fields?.get("options")
        return fields != null && QUESTION_PARTS.containsAll(fields.keys) &&
            isTextOrMissing(fields, "header") && isSwitchOrMissing(fields["multiSelect"]) &&
            (options == null || (options as? JsonArray)?.all(::isKnownOption) == true)
    }

    private fun isKnownOption(item: JsonElement): Boolean = item is JsonObject &&
        OPTION_PARTS.containsAll(item.keys) && isTextOrMissing(item, "description")

    private fun isTextOrMissing(fields: JsonObject, name: String) = name !in fields || fields[name].string() != null

    private fun isSwitchOrMissing(value: JsonElement?) =
        value == null || (value as? JsonPrimitive)?.takeUnless { it.isString }?.booleanOrNull != null

    private fun questionOf(item: JsonElement): AgentQuestion? {
        val fields = item as? JsonObject
        val text = fields?.get("question").string()?.takeIf { it.isNotBlank() }
        val items = (fields?.get("options") as? JsonArray).orEmpty()
        val options = items.mapNotNull(::optionOf)
        return if (text == null || options.size != items.size) {
            null
        } else {
            AgentQuestion(text, fields?.get("header").string(), options, fields?.get("multiSelect").isTrue())
        }
    }

    private fun optionOf(item: JsonElement): QuestionOption? {
        val fields = item as? JsonObject
        val label = fields?.get("label").string()?.takeIf { it.isNotEmpty() }
        return label?.let { QuestionOption(it, fields?.get("description").string()) }
    }
}
