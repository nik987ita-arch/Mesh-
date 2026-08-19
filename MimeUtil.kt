package com.peermesh.app.util

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileOutputStream

object MimeUtil {
    fun guessFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    fun copyToCache(ctx: Context, uri: Uri, baseName: String): File {
        val cr = ctx.contentResolver
        val mime = cr.getType(uri) ?: guessFromName(baseName)
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?: baseName.substringAfterLast('.', "bin")
        val out = File(ctx.cacheDir, "send_${System.currentTimeMillis()}.$ext")
        cr.openInputStream(uri).use { input ->
            FileOutputStream(out).use { output ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input?.read(buf) ?: -1
                    if (n <= 0) break
                    output.write(buf, 0, n)
                }
            }
        }
        return out
    }
}
