package com.nexfm

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileNotFoundException

class Prov : ContentProvider() {
    companion object {
        fun uri(f: File): Uri = Uri.parse("content://com.nexfm.files/" + Uri.encode(f.absolutePath))

        fun mime(name: String): String {
            val dot = name.lastIndexOf('.')
            val ext = if (dot >= 0) name.substring(dot + 1).lowercase() else ""
            if (ext == "apk") return "application/vnd.android.package-archive"
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        }
    }

    private fun file(u: Uri): File {
        val seg = u.lastPathSegment
        val raw = if (!seg.isNullOrEmpty()) seg else Uri.decode(u.encodedPath?.removePrefix("/") ?: "")
        return File(raw)
    }

    override fun onCreate(): Boolean = true

    override fun getType(u: Uri): String = mime(file(u).name)

    @Throws(FileNotFoundException::class)
    override fun openFile(u: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.MODE_READ_ONLY)

    override fun query(
        u: Uri,
        p: Array<out String>?,
        s: String?,
        a: Array<out String>?,
        o: String?,
    ): Cursor {
        val c = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
        val f = file(u)
        c.addRow(arrayOf<Any>(f.name, f.length()))
        return c
    }

    override fun insert(u: Uri, v: ContentValues?): Uri? = null
    override fun delete(u: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int = 0
}
