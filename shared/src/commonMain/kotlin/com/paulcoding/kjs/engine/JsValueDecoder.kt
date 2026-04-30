package com.paulcoding.kjs.engine

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.serializer

/**
 * Converts a plain Kotlin value (produced by platform-specific JS value unwrapping) into a
 * kotlinx.serialization [JsonElement] tree.
 *
 * Supported input types:
 * - `null`          → [JsonNull]
 * - [String]        → [JsonPrimitive]
 * - [Boolean]       → [JsonPrimitive]
 * - [Number]        → [JsonPrimitive]
 * - [List]          → [JsonArray]
 * - [Map]           → [JsonObject] (only string keys are kept)
 */
fun Any?.toJsonElement(): JsonElement {
    return when (this) {
        null -> JsonNull
        is String -> JsonPrimitive(this)
        is Boolean -> JsonPrimitive(this)
        is Number -> JsonPrimitive(this)
        is List<*> -> JsonArray(map { it.toJsonElement() })
        is Map<*, *> -> {
            JsonObject(
                mapNotNull { (k, v) ->
                    (k as? String)?.let { it to v.toJsonElement() }
                }.toMap()
            )
        }
        else -> throw IllegalArgumentException("Unsupported type for JSON conversion: ${this::class}")
    }
}

/**
 * Decodes a plain Kotlin value into the requested type [T].
 *
 * - If [T] is serializable (e.g. a data class, primitive, or `List<Todo>`), the plain value is first
 *   turned into a [JsonElement] and then deserialized with kotlinx.serialization.
 * - For [String] values, an attempt is made to parse them as JSON first (so a JSON text response
 *   can be deserialized directly into a data class).
 * - If [T] is not serializable (e.g. `Any?` or `Map<String, Any?>`), the value is returned as-is.
 * - If JSON deserialization fails and the plain value is already an instance of [T], it is returned
 *   directly (fallback for cases where a JSON string was intended as a raw [String]).
 */
inline fun <reified T> decodePlainValue(value: Any?): T {
    val jsonSerializer = try {
        serializer<T>()
    } catch (e: SerializationException) {
        e.printStackTrace()
        null
    }

    return if (jsonSerializer != null) {
        val jsonElement = when (value) {
            is String -> {
                try {
                    json.parseToJsonElement(value)
                } catch (_: Exception) {
                    value.toJsonElement()
                }
            }
            else -> value.toJsonElement()
        }
        try {
            json.decodeFromJsonElement(jsonSerializer, jsonElement)
        } catch (e: SerializationException) {
            if (value is T) {
                value
            } else {
                throw e
            }
        }
    } else {
        value as T
    }
}
