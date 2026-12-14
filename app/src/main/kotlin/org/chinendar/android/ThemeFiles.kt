package org.chinendar.android

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.InputStream

data class NamedTheme(val name: String, val style: Appearance)

fun validThemeName(name: String,names: List<String>,previous: String? = null) =
    name.isNotBlank() && name.length<=60 && name==name.trim() &&
        name.none { it.isISOControl() || it=='/' || it=='\\' } &&
        names.none { it!=previous && it.equals(name,ignoreCase=true) }

fun availableName(proposed: String,names: List<String>): String {
    val base = proposed.filterNot { it.isISOControl() || it=='/' || it=='\\' }
        .take(60).trim().ifBlank { "Chinendar" }
    if (validThemeName(base,names)) return base
    var i = 2
    while (true) {
        val suffix = " ($i)"
        val candidate = base.take(60-suffix.length).trimEnd()+suffix
        if (validThemeName(candidate,names)) return candidate
        i++
    }
}

internal fun readTheme(input: InputStream): Appearance {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = input.read(buffer)
        if (count<0) break
        require(count>0 && out.size()+count<=ThemeJson.LIMIT)
        out.write(buffer,0,count)
    }
    return ThemeJson.parse(out.toString("UTF-8"))
}

fun ContentResolver.importTheme(uri: Uri): NamedTheme {
    val name = query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
        if (it.moveToFirst()) it.getString(0)?.substringBeforeLast('.') else null
    }
    val style = requireNotNull(openInputStream(uri)).use(::readTheme)
    return NamedTheme(name ?: "Chinendar",style)
}

fun ContentResolver.exportTheme(uri: Uri,style: Appearance) {
    requireNotNull(openOutputStream(uri,"wt")).bufferedWriter().use { it.write(ThemeJson.export(style)) }
}
