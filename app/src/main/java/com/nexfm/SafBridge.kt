package com.nexfm

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

enum class VolumeKind { ROOT, INTERNAL, SDCARD, USB }

data class StorageVolumeInfo(
    val id: String,
    val label: String,
    val path: String,
    val kind: VolumeKind,
    val usedBytes: Long,
    val totalBytes: Long,
    val freeBytes: Long,
    val safGranted: Boolean,
    val writable: Boolean,
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Menjembatani penyimpanan lokal, SD Card eksternal, dan USB OTG dengan fallback Storage Access Framework
 * (DocumentFile + persistableUriPermission) ketika akses File langsung dibatasi oleh Android.
 */
class SafBridge(private val ctx: Context) {
    private val sp = ctx.getSharedPreferences("nexfm_saf", Context.MODE_PRIVATE)

    fun saveTreeUri(rootPath: String, uri: Uri) {
        try {
            ctx.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            try {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
        }
        sp.edit().putString("tree:$rootPath", uri.toString()).apply()
    }

    fun treeUriFor(file: File): Pair<String, Uri>? {
        val path = file.absolutePath
        val persisted = ctx.contentResolver.persistedUriPermissions.map { it.uri.toString() }.toSet()
        var bestRoot = ""
        var bestUri: Uri? = null
        for ((k, v) in sp.all) {
            if (!k.startsWith("tree:") || v !is String) continue
            val root = k.removePrefix("tree:")
            if ((path == root || path.startsWith("$root/")) && root.length >= bestRoot.length && v in persisted) {
                bestRoot = root
                bestUri = Uri.parse(v)
            }
        }
        if (bestUri != null) return bestRoot to bestUri
        return null
    }

    fun hasSafFor(rootPath: String): Boolean {
        val v = sp.getString("tree:$rootPath", null) ?: return false
        return ctx.contentResolver.persistedUriPermissions.any { it.uri.toString() == v && it.isWritePermission }
    }

    fun buildOpenTreeIntent(rootPath: String): Intent {
        val sm = ctx.getSystemService(StorageManager::class.java)
        if (Build.VERSION.SDK_INT >= 29 && sm != null) {
            val match = sm.storageVolumes.firstOrNull { vol ->
                volumeDirectory(vol)?.absolutePath == rootPath
            }
            if (match != null) {
                return match.createOpenDocumentTreeIntent()
            }
        }
        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PREFIX_URI_PERMISSION,
            )
        }
    }

    fun listVolumes(): List<StorageVolumeInfo> {
        val out = mutableListOf<StorageVolumeInfo>()
        val seenPaths = HashSet<String>()

        // 1. Direktori Akar (/)
        addVolumeIfValid(out, seenPaths, id = "root", label = "Direktori Akar (/)", path = "/", kind = VolumeKind.ROOT)

        // 2. Penyimpanan Internal Utama
        val primary = Environment.getExternalStorageDirectory()
        addVolumeIfValid(
            out,
            seenPaths,
            id = "internal",
            label = "Penyimpanan Internal",
            path = primary.absolutePath,
            kind = VolumeKind.INTERNAL,
        )

        // 3. Volume StorageManager (SD Card & USB OTG)
        val sm = ctx.getSystemService(StorageManager::class.java)
        if (sm != null) {
            for (vol in sm.storageVolumes) {
                if (vol.state != Environment.MEDIA_MOUNTED && vol.state != Environment.MEDIA_MOUNTED_READ_ONLY) continue
                val dir = volumeDirectory(vol) ?: continue
                val path = dir.absolutePath
                if (path in seenPaths) continue
                val desc = vol.getDescription(ctx) ?: dir.name
                val lower = (desc + " " + path).lowercase()
                val kind = when {
                    !vol.isRemovable -> VolumeKind.INTERNAL
                    lower.contains("usb") || lower.contains("otg") || lower.contains("flash") -> VolumeKind.USB
                    else -> VolumeKind.SDCARD
                }
                val label = when {
                    desc.isNotBlank() && kind == VolumeKind.USB -> "USB OTG ($desc)"
                    desc.isNotBlank() && kind == VolumeKind.SDCARD -> "SD Card ($desc)"
                    kind == VolumeKind.USB -> "USB OTG (${dir.name})"
                    else -> "SD Card (${dir.name})"
                }
                addVolumeIfValid(out, seenPaths, id = vol.uuid ?: path, label = label, path = path, kind = kind)
            }
        }

        // 4. Fallback scan /storage untuk SD Card / OTG yang terpasang
        val storageDir = File("/storage")
        storageDir.listFiles()?.sortedBy { it.name }?.forEach { child ->
            if (!child.isDirectory) return@forEach
            val n = child.name
            if (n == "emulated" || n == "self" || n == "enc_emulated") return@forEach
            if (child.absolutePath in seenPaths) return@forEach
            val kind = if (n.lowercase().contains("usb")) VolumeKind.USB else VolumeKind.SDCARD
            val label = if (kind == VolumeKind.USB) "USB OTG ($n)" else "SD Card ($n)"
            addVolumeIfValid(out, seenPaths, id = n, label = label, path = child.absolutePath, kind = kind)
        }

        return out
    }

    private fun volumeDirectory(vol: StorageVolume): File? {
        if (Build.VERSION.SDK_INT >= 30) {
            return vol.directory
        }
        return try {
            val m = StorageVolume::class.java.getMethod("getPathFile")
            m.invoke(vol) as? File
        } catch (_: Exception) {
            val uuid = vol.uuid
            if (vol.isPrimary) Environment.getExternalStorageDirectory()
            else if (!uuid.isNullOrEmpty()) File("/storage/$uuid")
            else null
        }
    }

    private fun addVolumeIfValid(
        out: MutableList<StorageVolumeInfo>,
        seen: MutableSet<String>,
        id: String,
        label: String,
        path: String,
        kind: VolumeKind,
    ) {
        if (!seen.add(path)) return
        val dir = File(path)
        val (used, total, free) = statsFor(dir)
        val saf = hasSafFor(path)
        val directWritable = dir.canWrite()
        out += StorageVolumeInfo(
            id = id,
            label = label,
            path = path,
            kind = kind,
            usedBytes = used,
            totalBytes = total,
            freeBytes = free,
            safGranted = saf,
            writable = directWritable || saf,
        )
    }

    fun statsFor(dir: File): Triple<Long, Long, Long> {
        return try {
            val st = StatFs(dir.absolutePath)
            val total = st.totalBytes
            val free = st.availableBytes
            val used = (total - free).coerceAtLeast(0L)
            Triple(used, total, free)
        } catch (_: Exception) {
            val total = dir.totalSpace
            val free = dir.usableSpace
            Triple((total - free).coerceAtLeast(0L), total, free)
        }
    }

    fun resolveDocument(file: File): DocumentFile? {
        val (rootPath, treeUri) = treeUriFor(file) ?: return null
        var doc = DocumentFile.fromTreeUri(ctx, treeUri) ?: return null
        val rel = file.absolutePath.removePrefix(rootPath).trim('/')
        if (rel.isEmpty()) return doc
        for (seg in rel.split('/')) {
            if (seg.isEmpty()) continue
            doc = doc.findFile(seg) ?: return null
        }
        return doc
    }

    fun resolveParentAndName(file: File): Pair<DocumentFile, String>? {
        val parent = file.parentFile ?: return null
        val parentDoc = resolveDocument(parent) ?: return null
        return parentDoc to file.name
    }

    fun listViaSaf(dir: File, showHidden: Boolean): List<FileItem>? {
        val doc = resolveDocument(dir) ?: return null
        if (!doc.isDirectory) return null
        return doc.listFiles().mapNotNull { child ->
            val name = child.name ?: return@mapNotNull null
            if (!showHidden && name.startsWith(".")) return@mapNotNull null
            FileItem(
                name = name,
                file = File(dir, name),
                dir = child.isDirectory,
                size = if (child.isDirectory) 0L else child.length(),
                time = child.lastModified(),
            )
        }
    }

    fun mkdir(dir: File): Boolean {
        if (dir.mkdir()) return true
        val (parentDoc, name) = resolveParentAndName(dir) ?: return false
        return parentDoc.createDirectory(name) != null
    }

    fun createNewFile(file: File): Boolean {
        try {
            if (file.createNewFile()) return true
        } catch (_: IOException) {
        }
        val (parentDoc, name) = resolveParentAndName(file) ?: return false
        return parentDoc.createFile(Prov.mime(name), name) != null
    }

    fun delete(file: File): Boolean {
        if (file.delete()) return true
        val doc = resolveDocument(file) ?: return false
        return doc.delete()
    }

    fun rename(from: File, to: File): Boolean {
        if (from.parentFile == to.parentFile && from.renameTo(to)) return true
        if (from.parentFile == to.parentFile) {
            val doc = resolveDocument(from) ?: return false
            return doc.renameTo(to.name)
        }
        return false
    }

    fun openInput(file: File): InputStream {
        return try {
            FileInputStream(file)
        } catch (e: IOException) {
            val doc = resolveDocument(file) ?: throw e
            ctx.contentResolver.openInputStream(doc.uri) ?: throw e
        }
    }

    fun openOutput(file: File): OutputStream {
        return try {
            FileOutputStream(file)
        } catch (e: IOException) {
            val existing = resolveDocument(file)
            val targetDoc = existing ?: run {
                val (parentDoc, name) = resolveParentAndName(file) ?: throw e
                parentDoc.createFile(Prov.mime(name), name) ?: throw e
            }
            ctx.contentResolver.openOutputStream(targetDoc.uri, "wt") ?: throw e
        }
    }
}
