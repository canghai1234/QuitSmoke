package com.quitsmook.app.data

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase

internal fun SQLiteDatabase.rows(
    sql: String,
    args: Array<out Any?> = emptyArray(),
    mapper: (Cursor) -> Any?,
): List<Any?> {
    val mappedArgs = args.map { it?.toString() ?: "" }.toTypedArray()
    return rawQuery(sql, mappedArgs).use { cursor ->
        val out = ArrayList<Any?>()
        while (cursor.moveToNext()) out.add(mapper(cursor))
        out
    }
}

@Suppress("UNCHECKED_CAST")
internal fun <T> SQLiteDatabase.rowList(
    sql: String,
    args: Array<out Any?> = emptyArray(),
    mapper: (Cursor) -> T,
): List<T> = rows(sql, args, mapper) as List<T>

internal fun <T> SQLiteDatabase.rowOne(
    sql: String,
    args: Array<out Any?> = emptyArray(),
    mapper: (Cursor) -> T,
): T? {
    val list = rowList(sql, args, mapper)
    return list.firstOrNull()
}

internal fun SQLiteDatabase.longValue(sql: String, args: Array<out Any?> = emptyArray()): Long {
    val mappedArgs = args.map { it?.toString() ?: "" }.toTypedArray()
    return rawQuery(sql, mappedArgs).use { cursor ->
        if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L
    }
}

internal fun SQLiteDatabase.doubleValue(sql: String, args: Array<out Any?> = emptyArray()): Double {
    val mappedArgs = args.map { it?.toString() ?: "" }.toTypedArray()
    return rawQuery(sql, mappedArgs).use { cursor ->
        if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getDouble(0) else 0.0
    }
}

internal fun Cursor.text(column: String): String {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) "" else getString(index).orEmpty()
}

internal fun Cursor.optText(column: String): String? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getString(index)
}

internal fun Cursor.long(column: String): Long {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) 0L else getLong(index)
}

internal fun Cursor.optLong(column: String): Long? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getLong(index)
}

internal fun Cursor.int(column: String): Int {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) 0 else getInt(index)
}

internal fun Cursor.optInt(column: String): Int? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getInt(index)
}

internal fun Cursor.optDouble(column: String): Double? {
    val index = getColumnIndexOrThrow(column)
    return if (isNull(index)) null else getDouble(index)
}
