package com.example.cases

import com.squareup.moshi.Moshi

enum class DynamicFieldType {
    TEXT,
    NUMBER,
    DATE,
    SELECT,
    RADIO,
    CHECKBOX,
    BOOLEAN,
    EMAIL,
    PHONE,
    ADDRESS,
    FILE,
    REPEATABLE,
    ;

    companion object {
        fun fromRaw(raw: String?): DynamicFieldType = when (raw?.trim()?.lowercase()) {
            "number", "int", "integer", "decimal" -> NUMBER
            "date" -> DATE
            "select", "dropdown" -> SELECT
            "radio" -> RADIO
            "checkbox" -> CHECKBOX
            "boolean", "bool", "switch" -> BOOLEAN
            "email" -> EMAIL
            "phone", "tel" -> PHONE
            "address", "textarea" -> ADDRESS
            "file" -> FILE
            "repeatable", "array", "table" -> REPEATABLE
            else -> TEXT
        }
    }
}

data class DynamicFieldOption(
    val value: String,
    val label: String,
)

data class RequiredWhenCondition(
    val key: String,
    val inValues: List<String>,
)

data class DynamicFormField(
    val key: String,
    val label: String,
    val type: DynamicFieldType,
    val required: Boolean = false,
    val placeholder: String? = null,
    val options: List<DynamicFieldOption> = emptyList(),
    val requiredWhen: RequiredWhenCondition? = null,
    val subFields: List<DynamicFormField> = emptyList(),
)

/**
 * Pure-JVM Moshi parser for `formSchema` JSON strings returned by `GET /api/services`
 * (`mobile-fa.md` Section 6).
 *
 * Parses `key`, `label`, `type`, `options`, `required`, `requiredWhen.key`, `requiredWhen.in`,
 * and nested `fields` for repeatable groups. Strips internal `__`-prefixed keys on submit.
 */
object FormSchemaParser {
    private val anyAdapter = Moshi.Builder().build().adapter(Any::class.java)
    private val listAdapter = Moshi.Builder().build().adapter(List::class.java)

    private val disallowedPassportFormKeys = setOf(
        "passportPath",
        "passportDraft",
        "passportPathCode",
        "passportWorkflow",
    )

    fun parse(formSchemaJson: String?): List<DynamicFormField> {
        if (formSchemaJson.isNullOrBlank()) return emptyList()
        val parsed = runCatching { anyAdapter.fromJson(formSchemaJson) }.getOrNull() ?: return emptyList()
        val rawList: List<*> = when (parsed) {
            is List<*> -> parsed
            is Map<*, *> -> (parsed["fields"] as? List<*>) ?: emptyList<Any?>()
            else -> emptyList<Any?>()
        }
        return parseFieldList(rawList)
    }

    private fun parseFieldList(rawList: List<*>): List<DynamicFormField> {
        val result = mutableListOf<DynamicFormField>()
        for (item in rawList) {
            val map = item as? Map<*, *> ?: continue
            val key = map["key"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            if (key.startsWith("__")) continue
            val label = map["label"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: key
            val type = DynamicFieldType.fromRaw(map["type"]?.toString())
            val required = (map["required"] as? Boolean) == true
            val placeholder = map["placeholder"]?.toString()?.takeIf { it.isNotBlank() }
            val options = parseOptions(map["options"], map["optionLabels"] as? Map<*, *>)
            val requiredWhen = parseRequiredWhen(map["requiredWhen"])
            val subFields = parseFieldList((map["fields"] as? List<*>) ?: emptyList<Any?>())
            result.add(
                DynamicFormField(
                    key = key,
                    label = label,
                    type = type,
                    required = required,
                    placeholder = placeholder,
                    options = options,
                    requiredWhen = requiredWhen,
                    subFields = subFields,
                ),
            )
        }
        return result
    }

    private fun parseOptions(raw: Any?, labels: Map<*, *>?): List<DynamicFieldOption> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            when (entry) {
                is String -> entry.trim().takeIf { it.isNotEmpty() }?.let { DynamicFieldOption(it, labels?.get(it) as? String ?: it) }
                is Map<*, *> -> {
                    val value = entry["value"]?.toString()?.trim()
                        ?: entry["id"]?.toString()?.trim()
                        ?: return@mapNotNull null
                    val label = entry["label"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: value
                    DynamicFieldOption(value = value, label = label)
                }
                else -> null
            }
        }
    }

    private fun parseRequiredWhen(raw: Any?): RequiredWhenCondition? {
        val map = raw as? Map<*, *> ?: return null
        val key = map["key"]?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val inList = (map["in"] as? List<*>)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { v -> v.isNotEmpty() } }
            ?: emptyList()
        if (inList.isEmpty()) return null
        return RequiredWhenCondition(key = key, inValues = inList)
    }

    fun isFieldVisibleAndRequired(
        field: DynamicFormField,
        values: Map<String, String>,
    ): Pair<Boolean, Boolean> {
        val cond = field.requiredWhen
        if (cond == null) return true to field.required
        val actual = values[cond.key]?.trim().orEmpty()
        val matched = cond.inValues.any { it.equals(actual, ignoreCase = true) }
        return matched to (matched && (field.required || cond.inValues.isNotEmpty()))
    }

    fun sanitizeFormDataForRequest(rawValues: Map<String, String>): Map<String, String> =
        rawValues
            .filterKeys { !it.startsWith("__") }
            .mapValues { (_, v) -> v.trim() }

    fun sanitizePassportFormData(rawValues: Map<String, String>): Map<String, String> =
        sanitizeFormDataForRequest(rawValues)
            .filterKeys { it !in disallowedPassportFormKeys }

    fun serializeFamilyMembersJson(members: List<Map<String, String>>): String =
        listAdapter.toJson(members)
}
