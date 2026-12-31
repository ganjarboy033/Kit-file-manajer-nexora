package com.nexfm.dest

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import java.io.File

/** dir = null berarti volume terlihat tapi tidak bisa diakses lewat path biasa. */
data class StorageRoot(val label: String, val dir: File?, val note: String)

object StorageRoots {
    fun list(context: Context): List<StorageRoot> {
        val sm = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager
        return sm.storageVolumes.map { v ->
            val dir = dirOf(context, sm, v)
            val label = if (v.isPrimary) "Lokal" else v.getDescription(context) // mis. "SD card" / "USB drive"
            val note = when {
                v.state != Environment.MEDIA_MOUNTED && v.state != Environment.MEDIA_MOUNTED_READ_ONLY -> "Tidak terpasang"
                dir == null || !dir.canRead() -> "Tidak bisa diakses"
                v.state == Environment.MEDIA_MOUNTED_READ_ONLY -> "Hanya baca"
                else -> "Sisa %.1f GB".format(dir.usableSpace / 1073741824.0)
            }
            StorageRoot(label, dir?.takeIf { it.canRead() }, note)
        }
    }

    private fun dirOf(context: Context, sm: StorageManager, v: StorageVolume): File? {
        if (Build.VERSION.SDK_INT >= 30) return v.directory
        if (v.isPrimary) return Environment.getExternalStorageDirectory()
        val app = context.getExternalFilesDirs(null).filterNotNull()
            .firstOrNull { sm.getStorageVolume(it)?.uuid == v.uuid }
        if (app != null) return File(app.absolutePath.substringBefore("/Android/"))
        return v.uuid?.let { File("/storage/$it") }?.takeIf { it.isDirectory }
    }
}
