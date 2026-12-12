package com.apps.kinety_mobile.platform.json

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray as KxJsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject as KxJsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Subconjunto de `org.json` (JSONObject / JSONArray) para código multiplataforma.
 *
 * Android trae `org.json` en el sistema, iOS no. Esta capa reproduce su comportamiento
 * (incluido que `optString` devuelve "null" para un null de JSON) para que los clientes
 * de la API funcionen igual en las dos plataformas.
 */
class JSONException(message: String) : RuntimeException(message)

private val parser = Json { isLenient = true }

private fun fromElement(element: JsonElement): Any = when (element) {
    is JsonNull -> JSONObject.NULL
    is KxJsonObject -> JSONObject().also { obj ->
        element.forEach { (k, v) -> obj.map[k] = fromElement(v) }
    }
    is KxJsonArray -> JSONArray().also { arr -> element.forEach { arr.list.add(fromElement(it)) } }
    is JsonPrimitive -> when {
        element.isString -> element.content
        element.content == "true" -> true
        element.content == "false" -> false
        else -> parseNumber(element.content)
    }
}

private fun parseNumber(raw: String): Any {
    val isDecimal = raw.any { it == '.' || it == 'e' || it == 'E' }
    if (!isDecimal) {
        raw.toLongOrNull()?.let { long ->
            return if (long in Int.MIN_VALUE..Int.MAX_VALUE) long.toInt() else long
        }
    }
    return raw.toDoubleOrNull() ?: throw JSONException("Número inválido: $raw")
}

private fun parseElement(text: String): JsonElement = try {
    parser.parseToJsonElement(text)
} catch (e: Exception) {
    throw JSONException(e.message ?: "JSON inválido")
}

/** Normaliza lo que se guarda con put(), como hace org.json. */
private fun wrap(value: Any?): Any? = when (value) {
    null -> null
    is JSONObject, is JSONArray, is String, is Boolean -> value
    is Int, is Long -> value
    is Short -> value.toInt()
    is Byte -> value.toInt()
    is Float -> value.toDouble()
    is Double -> {
        if (value.isNaN() || value.isInfinite()) throw JSONException("Número no permitido: $value")
        value
    }
    is Collection<*> -> JSONArray(value)
    is Map<*, *> -> JSONObject().also { obj -> value.forEach { (k, v) -> obj.put(k.toString(), v) } }
    is Char -> value.toString()
    else -> if (value === JSONObject.NULL) value else value.toString()
}

internal fun valueToString(value: Any?): String? = when (value) {
    null -> null
    is String -> value
    is Double -> numberToString(value)
    else -> value.toString()
}

private fun numberToString(value: Double): String {
    if (value == value.toLong().toDouble() && value >= Long.MIN_VALUE && value <= Long.MAX_VALUE) {
        return value.toLong().toString()
    }
    return value.toString()
}

private fun toInt(value: Any?): Int? = when (value) {
    is Int -> value
    is Long -> value.toInt()
    is Double -> value.toInt()
    is String -> value.trim().toDoubleOrNull()?.toInt()
    else -> null
}

private fun toLong(value: Any?): Long? = when (value) {
    is Int -> value.toLong()
    is Long -> value
    is Double -> value.toLong()
    is String -> value.trim().toDoubleOrNull()?.toLong()
    else -> null
}

private fun toDouble(value: Any?): Double? = when (value) {
    is Int -> value.toDouble()
    is Long -> value.toDouble()
    is Double -> value
    is String -> value.trim().toDoubleOrNull()
    else -> null
}

private fun toBoolean(value: Any?): Boolean? = when (value) {
    is Boolean -> value
    is String -> when {
        value.equals("true", ignoreCase = true) -> true
        value.equals("false", ignoreCase = true) -> false
        else -> null
    }
    else -> null
}

private fun quote(value: String, sb: StringBuilder) {
    sb.append('"')
    for (ch in value) {
        when (ch) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            '\b' -> sb.append("\\b")
            '\u000C' -> sb.append("\\f")
            else -> if (ch < ' ') {
                sb.append("\\u")
                sb.append(ch.code.toString(16).padStart(4, '0'))
            } else {
                sb.append(ch)
            }
        }
    }
    sb.append('"')
}

private fun write(value: Any?, sb: StringBuilder) {
    when (value) {
        null -> sb.append("null")
        is JSONObject -> value.writeTo(sb)
        is JSONArray -> value.writeTo(sb)
        is String -> quote(value, sb)
        is Double -> sb.append(numberToString(value))
        else -> if (value === JSONObject.NULL) sb.append("null") else sb.append(value.toString())
    }
}

class JSONObject() {
    internal val map: LinkedHashMap<String, Any> = LinkedHashMap()

    constructor(json: String) : this() {
        val element = parseElement(json)
        if (element !is KxJsonObject) throw JSONException("Se esperaba un objeto JSON")
        element.forEach { (k, v) -> map[k] = fromElement(v) }
    }

    constructor(values: Map<String, Any?>) : this() {
        values.forEach { (k, v) -> put(k, v) }
    }

    companion object {
        /** Equivalente a `JSONObject.NULL`: un null explícito dentro del JSON. */
        val NULL: Any = object {
            override fun equals(other: Any?): Boolean = other == null || other === this
            override fun hashCode(): Int = 0
            override fun toString(): String = "null"
        }
    }

    fun length(): Int = map.size
    fun has(name: String): Boolean = map.containsKey(name)
    fun isNull(name: String): Boolean {
        val v = map[name]
        return v == null || v === NULL
    }
    fun keys(): Iterator<String> = map.keys.toList().iterator()
    fun names(): JSONArray? = if (map.isEmpty()) null else JSONArray(map.keys.toList())
    fun remove(name: String): Any? = map.remove(name)

    fun put(name: String, value: Any?): JSONObject {
        val wrapped = wrap(value)
        if (wrapped == null) map.remove(name) else map[name] = wrapped
        return this
    }
    fun put(name: String, value: Boolean): JSONObject = put(name, value as Any?)
    fun put(name: String, value: Int): JSONObject = put(name, value as Any?)
    fun put(name: String, value: Long): JSONObject = put(name, value as Any?)
    fun put(name: String, value: Double): JSONObject = put(name, value as Any?)
    fun putOpt(name: String?, value: Any?): JSONObject {
        if (name == null || value == null) return this
        return put(name, value)
    }

    fun opt(name: String): Any? = map[name]
    fun get(name: String): Any = map[name] ?: throw JSONException("No value for $name")

    fun optString(name: String): String = optString(name, "")
    fun optString(name: String, fallback: String): String = valueToString(map[name]) ?: fallback
    fun getString(name: String): String = valueToString(get(name)) ?: throw JSONException("No value for $name")

    fun optInt(name: String): Int = optInt(name, 0)
    fun optInt(name: String, fallback: Int): Int = toInt(map[name]) ?: fallback
    fun getInt(name: String): Int = toInt(get(name)) ?: throw JSONException("Value at $name is not an int")

    fun optLong(name: String): Long = optLong(name, 0L)
    fun optLong(name: String, fallback: Long): Long = toLong(map[name]) ?: fallback
    fun getLong(name: String): Long = toLong(get(name)) ?: throw JSONException("Value at $name is not a long")

    fun optDouble(name: String): Double = optDouble(name, Double.NaN)
    fun optDouble(name: String, fallback: Double): Double = toDouble(map[name]) ?: fallback
    fun getDouble(name: String): Double = toDouble(get(name)) ?: throw JSONException("Value at $name is not a double")

    fun optBoolean(name: String): Boolean = optBoolean(name, false)
    fun optBoolean(name: String, fallback: Boolean): Boolean = toBoolean(map[name]) ?: fallback
    fun getBoolean(name: String): Boolean = toBoolean(get(name)) ?: throw JSONException("Value at $name is not a boolean")

    fun optJSONObject(name: String): JSONObject? = map[name] as? JSONObject
    fun getJSONObject(name: String): JSONObject = get(name) as? JSONObject
        ?: throw JSONException("Value at $name is not a JSONObject")

    fun optJSONArray(name: String): JSONArray? = map[name] as? JSONArray
    fun getJSONArray(name: String): JSONArray = get(name) as? JSONArray
        ?: throw JSONException("Value at $name is not a JSONArray")

    internal fun writeTo(sb: StringBuilder) {
        sb.append('{')
        var first = true
        for ((k, v) in map) {
            if (!first) sb.append(',')
            first = false
            quote(k, sb)
            sb.append(':')
            write(v, sb)
        }
        sb.append('}')
    }

    override fun toString(): String = StringBuilder().also { writeTo(it) }.toString()
}

class JSONArray() {
    internal val list: MutableList<Any> = mutableListOf()

    constructor(json: String) : this() {
        val element = parseElement(json)
        if (element !is KxJsonArray) throw JSONException("Se esperaba un arreglo JSON")
        element.forEach { list.add(fromElement(it)) }
    }

    constructor(values: Collection<*>) : this() {
        values.forEach { put(it) }
    }

    fun length(): Int = list.size

    fun put(value: Any?): JSONArray {
        list.add(wrap(value) ?: JSONObject.NULL)
        return this
    }
    fun put(value: Boolean): JSONArray = put(value as Any?)
    fun put(value: Int): JSONArray = put(value as Any?)
    fun put(value: Long): JSONArray = put(value as Any?)
    fun put(value: Double): JSONArray = put(value as Any?)
    fun put(index: Int, value: Any?): JSONArray {
        val wrapped = wrap(value) ?: JSONObject.NULL
        while (list.size <= index) list.add(JSONObject.NULL)
        list[index] = wrapped
        return this
    }
    fun remove(index: Int): Any? = if (index in list.indices) list.removeAt(index) else null

    fun isNull(index: Int): Boolean {
        val v = opt(index)
        return v == null || v === JSONObject.NULL
    }
    fun opt(index: Int): Any? = list.getOrNull(index)
    fun get(index: Int): Any = list.getOrNull(index) ?: throw JSONException("Index $index out of range")

    fun optString(index: Int): String = optString(index, "")
    fun optString(index: Int, fallback: String): String = valueToString(opt(index)) ?: fallback
    fun getString(index: Int): String = valueToString(get(index)) ?: throw JSONException("No value at $index")

    fun optInt(index: Int): Int = optInt(index, 0)
    fun optInt(index: Int, fallback: Int): Int = toInt(opt(index)) ?: fallback
    fun getInt(index: Int): Int = toInt(get(index)) ?: throw JSONException("Value at $index is not an int")

    fun optLong(index: Int, fallback: Long = 0L): Long = toLong(opt(index)) ?: fallback
    fun getLong(index: Int): Long = toLong(get(index)) ?: throw JSONException("Value at $index is not a long")

    fun optDouble(index: Int, fallback: Double = Double.NaN): Double = toDouble(opt(index)) ?: fallback

    fun optBoolean(index: Int, fallback: Boolean = false): Boolean = toBoolean(opt(index)) ?: fallback
    fun getBoolean(index: Int): Boolean = toBoolean(get(index)) ?: throw JSONException("Value at $index is not a boolean")

    fun optJSONObject(index: Int): JSONObject? = opt(index) as? JSONObject
    fun getJSONObject(index: Int): JSONObject = get(index) as? JSONObject
        ?: throw JSONException("Value at $index is not a JSONObject")

    fun optJSONArray(index: Int): JSONArray? = opt(index) as? JSONArray
    fun getJSONArray(index: Int): JSONArray = get(index) as? JSONArray
        ?: throw JSONException("Value at $index is not a JSONArray")

    internal fun writeTo(sb: StringBuilder) {
        sb.append('[')
        list.forEachIndexed { i, v ->
            if (i > 0) sb.append(',')
            write(v, sb)
        }
        sb.append(']')
    }

    override fun toString(): String = StringBuilder().also { writeTo(it) }.toString()
}
