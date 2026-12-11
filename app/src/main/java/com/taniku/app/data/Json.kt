package com.taniku.app.data

import org.json.JSONArray
import org.json.JSONObject

/** Salinan dalam (deep copy) untuk nilai JSON apa pun. */
fun cloneJson(value: Any?): Any? = when (value) {
    is JSONObject -> JSONObject(value.toString())
    is JSONArray -> JSONArray(value.toString())
    else -> value
}

fun JSONObject.deepCopy(): JSONObject = JSONObject(toString())

fun JSONArray.deepCopy(): JSONArray = JSONArray(toString())

/**
 * Stringify kanonik yang setara dengan stableStringify() versi web:
 * key objek diurutkan, elemen array diurutkan, sehingga perbedaan urutan
 * tidak dianggap sebagai perubahan data.
 */
fun stableStringify(value: Any?): String = StringBuilder().also { appendStable(it, value) }.toString()

/** Format angka seperti JSON.stringify() JavaScript: 100.0 -> "100". */
fun jsNumber(d: Double): String {
    if (!d.isFinite()) return "null"
    if (d == Math.floor(d) && kotlin.math.abs(d) < 1e15) return d.toLong().toString()
    return d.toString()
}

private fun appendStable(sb: StringBuilder, value: Any?) {
    when (value) {
        null, JSONObject.NULL -> sb.append("null")
        is JSONObject -> {
            val keys = value.keys().asSequence().toList().sorted()
            sb.append('{')
            keys.forEachIndexed { index, key ->
                if (index > 0) sb.append(',')
                sb.append(JSONObject.quote(key)).append(':')
                appendStable(sb, value.opt(key))
            }
            sb.append('}')
        }
        is JSONArray -> {
            val items = (0 until value.length()).map { stableStringify(value.opt(it)) }.sorted()
            sb.append('[').append(items.joinToString(",")).append(']')
        }
        is String -> sb.append(JSONObject.quote(value))
        is Boolean -> sb.append(value)
        is Double -> sb.append(jsNumber(value))
        is Float -> sb.append(jsNumber(value.toDouble()))
        is Number -> sb.append(value.toString())
        else -> sb.append(JSONObject.quote(value.toString()))
    }
}

/** Number(v) ala JavaScript. Nilai non-finite (NaN/Infinity) dianggap 0. */
fun toNumber(value: Any?): Double = when (value) {
    null, JSONObject.NULL -> 0.0
    is Number -> value.toDouble().takeIf { it.isFinite() } ?: 0.0
    is String -> value.trim().toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
    is Boolean -> if (value) 1.0 else 0.0
    else -> 0.0
}

/** String(v) ala JavaScript, dengan null menjadi string kosong. */
fun toText(value: Any?): String = when (value) {
    null, JSONObject.NULL -> ""
    is String -> value
    is Double -> jsNumber(value)
    is Float -> jsNumber(value.toDouble())
    is Number -> value.toString()
    else -> value.toString()
}

/** Angka yang disimpan sebagai Long bila bulat agar JSON tetap rapi. */
fun numberForJson(d: Double): Any = when {
    !d.isFinite() -> 0L
    d == Math.floor(d) && kotlin.math.abs(d) < 9.0e15 -> d.toLong()
    else -> d
}

fun JSONObject.putNumber(key: String, d: Double): JSONObject = put(key, numberForJson(d))

fun JSONObject.putNumber(key: String, value: Long): JSONObject = put(key, value)

fun JSONObject.putText(key: String, value: String?): JSONObject = put(key, value ?: "")

fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

fun JSONObject.optObject(key: String): JSONObject? = optJSONObject(key)

fun JSONObject.text(key: String): String = toText(opt(key))

fun JSONObject.num(key: String): Double = toNumber(opt(key))

fun JSONObject.idOf(): Long = optLong("id", 0L)

fun jsonObjectOf(vararg pairs: Pair<String, Any?>): JSONObject = JSONObject().apply {
    pairs.forEach { (k, v) -> put(k, v) }
}

fun jsonArrayOf(items: Iterable<Any?>): JSONArray = JSONArray().apply { items.forEach { put(it) } }
