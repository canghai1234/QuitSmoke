package com.quitsmook.app.data

import java.math.BigDecimal
import java.security.MessageDigest

/**
 * Canonical, compact JSON used by the original Qt backup format.
 * QJsonDocument sorts object keys and writes UTF-8 without escaping non-ASCII text.
 */
object BackupCodec {
    fun canonical(value: Any?): String = when (value) {
        null -> "null"
        is String -> quote(value)
        is Boolean -> if (value) "true" else "false"
        is Int -> value.toString()
        is Long -> value.toString()
        is Float -> number(value.toDouble())
        is Double -> number(value)
        is Map<*, *> -> value.keys
            .map { it.toString() }
            .sorted()
            .joinToString(prefix = "{", postfix = "}", separator = ",") { key ->
                quote(key) + ":" + canonical(value[key])
            }
        is Iterable<*> -> value.joinToString(prefix = "[", postfix = "]", separator = ",") { canonical(it) }
        is Array<*> -> value.joinToString(prefix = "[", postfix = "]", separator = ",") { canonical(it) }
        else -> throw IllegalArgumentException("Unsupported JSON value: ${value::class.java.name}")
    }

    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun number(value: Double): String {
        require(!value.isNaN() && !value.isInfinite()) { "Invalid JSON number" }
        val decimal = BigDecimal.valueOf(value).stripTrailingZeros()
        return if (decimal.scale() <= 0) decimal.toBigIntegerExact().toString() else decimal.toPlainString()
    }

    private fun quote(value: String): String {
        val out = StringBuilder(value.length + 2)
        out.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (ch.code < 0x20) out.append("\\u%04x".format(ch.code)) else out.append(ch)
            }
        }
        out.append('"')
        return out.toString()
    }
}
