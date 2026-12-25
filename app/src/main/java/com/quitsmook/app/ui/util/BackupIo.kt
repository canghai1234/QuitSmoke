package com.quitsmook.app.ui.util

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream

const val MAX_BACKUP_BYTES = 128 * 1024 * 1024

fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalArgumentException("无法打开所选文件")
    input.use { stream ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > MAX_BACKUP_BYTES) throw IllegalArgumentException("所选文件超过 128 MB")
            out.write(buffer, 0, read)
        }
        return@runCatching out.toString(Charsets.UTF_8.name())
    }
}

fun writeTextToUri(context: Context, uri: Uri, text: String): Result<Unit> = runCatching {
    val output = context.contentResolver.openOutputStream(uri, "wt")
        ?: throw IllegalArgumentException("无法写入所选位置")
    output.use { it.write(text.toByteArray(Charsets.UTF_8)) }
}
