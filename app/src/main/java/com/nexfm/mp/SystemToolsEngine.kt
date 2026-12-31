package com.nexfm.mp

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.nexfm.SafBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.Locale

enum class ShellPrivilege(val label: String) {
    STANDARD("Shell Biasa (sh)"),
    ROOT("Root (su)"),
    SHIZUKU("Shizuku"),
}

data class ShellExecResult(
    val exitCode: Int,
    val output: String,
)

data class SqliteColumnInfo(
    val cid: Int,
    val name: String,
    val type: String,
    val isPk: Boolean,
)

data class SqliteTableInfo(
    val name: String,
    val rowCount: Long,
    val columns: List<SqliteColumnInfo>,
)

data class SqliteQueryResult(
    val columns: List<String>,
    val rows: List<List<String>>,
    val rowIds: List<Long?>,
    val message: String = "",
)

data class ShizukuStatus(
    val appInstalled: Boolean,
    val binderAlive: Boolean,
    val permissionGranted: Boolean,
    val uid: Int = -1,
    val version: Int = -1,
)

data class ShizukuFileEntry(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val size: Long,
    val appLabel: String? = null,
)

object SystemToolsEngine {

    // ---- Command Shell ----

    suspend fun runShellCommand(
        command: String,
        workingDir: File,
        privilege: ShellPrivilege,
        onChunk: (String) -> Unit,
    ): Int = withContext(Dispatchers.IO) {
        val dir = if (workingDir.isDirectory) workingDir else File("/")
        val proc: Process = when (privilege) {
            ShellPrivilege.STANDARD -> {
                ProcessBuilder("sh", "-c", command)
                    .directory(dir)
                    .redirectErrorStream(true)
                    .start()
            }
            ShellPrivilege.ROOT -> {
                ProcessBuilder("su", "-c", command)
                    .directory(dir)
                    .redirectErrorStream(true)
                    .start()
            }
            ShellPrivilege.SHIZUKU -> {
                startShizukuProcess(arrayOf("sh", "-c", command), dir.absolutePath)
            }
        }
        try {
            runCatching { proc.outputStream.close() }
            InputStreamReader(proc.inputStream, Charsets.UTF_8).use { reader ->
                val buf = CharArray(2048)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val r = reader.read(buf)
                    if (r <= 0) break
                    onChunk(String(buf, 0, r))
                }
            }
            proc.waitFor()
        } finally {
            runCatching { proc.destroy() }
        }
    }

    private fun startShizukuProcess(cmd: Array<String>, dir: String?): Process {
        if (!Shizuku.pingBinder()) {
            throw IllegalStateException("Layanan Shizuku belum berjalan.")
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            throw IllegalStateException("Izin Shizuku belum diberikan.")
        }
        val method = Shizuku::class.java.getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java,
        )
        method.isAccessible = true
        return method.invoke(null, cmd, null, dir) as? Process
            ?: throw IllegalStateException("Gagal memulai proses Shizuku")
    }

    // ---- SQLite Inspector & Editor ----

    suspend fun inspectSqliteTables(dbFile: File): Pair<Boolean, List<SqliteTableInfo>> = withContext(Dispatchers.IO) {
        val (db, readOnly) = openSqliteSafe(dbFile)
        db.use { conn ->
            val tables = mutableListOf<SqliteTableInfo>()
            conn.rawQuery(
                "SELECT name FROM sqlite_master WHERE type IN ('table','view') AND name NOT LIKE 'sqlite_%' ORDER BY name",
                null,
            ).use { cur ->
                while (cur.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val tName = cur.getString(0)
                    val cols = mutableListOf<SqliteColumnInfo>()
                    conn.rawQuery("PRAGMA table_info(${quoteIdent(tName)})", null).use { c2 ->
                        while (c2.moveToNext()) {
                            cols.add(
                                SqliteColumnInfo(
                                    cid = c2.getInt(0),
                                    name = c2.getString(1) ?: "",
                                    type = c2.getString(2) ?: "",
                                    isPk = c2.getInt(5) > 0,
                                ),
                            )
                        }
                    }
                    val count = runCatching {
                        conn.rawQuery("SELECT COUNT(*) FROM ${quoteIdent(tName)}", null).use { c3 ->
                            if (c3.moveToFirst()) c3.getLong(0) else 0L
                        }
                    }.getOrDefault(0L)
                    tables.add(SqliteTableInfo(tName, count, cols))
                }
            }
            readOnly to tables
        }
    }

    suspend fun queryTable(
        dbFile: File,
        tableName: String,
        limit: Int = 100,
        offset: Int = 0,
    ): SqliteQueryResult = withContext(Dispatchers.IO) {
        val (db, _) = openSqliteSafe(dbFile)
        db.use { conn ->
            val sqlWithRowId = "SELECT rowid AS __gz_rowid__, * FROM ${quoteIdent(tableName)} LIMIT $limit OFFSET $offset"
            val result = runCatching {
                conn.rawQuery(sqlWithRowId, null).use { readCursor(it, hasHiddenRowId = true) }
            }.getOrElse {
                conn.rawQuery("SELECT * FROM ${quoteIdent(tableName)} LIMIT $limit OFFSET $offset", null).use {
                    readCursor(it, hasHiddenRowId = false)
                }
            }
            result
        }
    }

    suspend fun executeRawSql(dbFile: File, sql: String): SqliteQueryResult = withContext(Dispatchers.IO) {
        val trimmed = sql.trim()
        val isSelect = trimmed.lowercase(Locale.ROOT).let {
            it.startsWith("select") || it.startsWith("pragma") || it.startsWith("explain") || it.startsWith("with")
        }
        val (db, readOnly) = openSqliteSafe(dbFile, forceWritable = !isSelect)
        db.use { conn ->
            if (isSelect) {
                conn.rawQuery(trimmed, null).use { readCursor(it, hasHiddenRowId = false) }
            } else {
                if (readOnly) throw IllegalStateException("Database terbuka dalam mode baca-saja (periksa izin file)")
                conn.execSQL(trimmed)
                SqliteQueryResult(emptyList(), emptyList(), emptyList(), "Kueri berhasil dijalankan")
            }
        }
    }

    suspend fun updateRowByRowId(
        dbFile: File,
        tableName: FileOrString,
        rowId: Long,
        values: Map<String, String?>,
    ) = withContext(Dispatchers.IO) {
        val db = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
        db.use { conn ->
            val cv = ContentValues()
            for ((k, v) in values) {
                if (v == null) cv.putNull(k) else cv.put(k, v)
            }
            conn.update(tableName.value, cv, "rowid = ?", arrayOf(rowId.toString()))
        }
    }

    @JvmInline
    value class FileOrString(val value: String)

    suspend fun deleteRowByRowId(dbFile: File, tableName: String, rowId: Long) = withContext(Dispatchers.IO) {
        val db = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
        db.use { conn ->
            conn.delete(tableName, "rowid = ?", arrayOf(rowId.toString()))
        }
    }

    private fun openSqliteSafe(dbFile: File, forceWritable: Boolean = false): Pair<SQLiteDatabase, Boolean> {
        if (dbFile.canWrite()) {
            val writable = runCatching {
                SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READWRITE)
            }.getOrNull()
            if (writable != null) return writable to false
        }
        if (forceWritable) {
            throw IllegalStateException("Berkas database tidak dapat ditulis: ${dbFile.path}")
        }
        return SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY) to true
    }

    private fun readCursor(cur: Cursor, hasHiddenRowId: Boolean): SqliteQueryResult {
        val allCols = cur.columnNames.toList()
        val startIdx = if (hasHiddenRowId && allCols.firstOrNull() == "__gz_rowid__") 1 else 0
        val cols = allCols.drop(startIdx)
        val rows = mutableListOf<List<String>>()
        val rowIds = mutableListOf<Long?>()
        while (cur.moveToNext()) {
            rowIds.add(if (startIdx == 1 && !cur.isNull(0)) cur.getLong(0) else null)
            val row = (startIdx until allCols.size).map { idx ->
                when (cur.getType(idx)) {
                    Cursor.FIELD_TYPE_NULL -> "NULL"
                    Cursor.FIELD_TYPE_INTEGER -> cur.getLong(idx).toString()
                    Cursor.FIELD_TYPE_FLOAT -> cur.getDouble(idx).toString()
                    Cursor.FIELD_TYPE_BLOB -> "<BLOB ${cur.getBlob(idx)?.size ?: 0} B>"
                    else -> cur.getString(idx) ?: ""
                }
            }
            rows.add(row)
        }
        return SqliteQueryResult(cols, rows, rowIds, "${rows.size} baris dimuat")
    }

    private fun quoteIdent(ident: String): String = "\"${ident.replace("\"", "\"\"")}\""

    // ---- Shizuku /Android/data & /Android/obb Bridge ----

    fun queryShizukuStatus(context: Context): ShizukuStatus {
        val installed = runCatching {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)
        val alive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val granted = alive && runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        val uid = if (alive) runCatching { Shizuku.getUid() }.getOrDefault(-1) else -1
        val ver = if (alive) runCatching { Shizuku.getVersion() }.getOrDefault(-1) else -1
        return ShizukuStatus(installed, alive, granted, uid, ver)
    }

    suspend fun listViaShizuku(context: Context, dirPath: String): List<ShizukuFileEntry> = withContext(Dispatchers.IO) {
        val cleanDir = dirPath.trimEnd('/').ifEmpty { "/" }
        val escaped = cleanDir.replace("'", "'\"'\"'")
        val script = """
            for p in '$escaped'/* '$escaped'/.*; do
              base=${'$'}{p##*/}
              [ "${'$'}base" = "." ] || [ "${'$'}base" = ".." ] && continue
              [ ! -e "${'$'}p" ] && continue
              if [ -d "${'$'}p" ]; then
                echo "D|0|${'$'}base"
              else
                sz=${'$'}(wc -c < "${'$'}p" 2>/dev/null || echo 0)
                echo "F|${'$'}sz|${'$'}base"
              fi
            done
        """.trimIndent()

        val sb = StringBuilder()
        runShellCommand(script, File("/"), ShellPrivilege.SHIZUKU) { sb.append(it) }
        val pm = context.packageManager
        sb.toString().lines().mapNotNull { line ->
            val parts = line.split('|', limit = 3)
            if (parts.size < 3) return@mapNotNull null
            val isDir = parts[0] == "D"
            val size = parts[1].trim().toLongOrNull() ?: 0L
            val name = parts[2].trim()
            if (name.isEmpty()) return@mapNotNull null
            val fullPath = "$cleanDir/$name"
            val appLabel = if (isDir && (cleanDir.endsWith("/Android/data") || cleanDir.endsWith("/Android/obb"))) {
                runCatching {
                    val ai = pm.getApplicationInfo(name, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrNull()
            } else null
            ShizukuFileEntry(name = name, path = fullPath, isDir = isDir, size = size, appLabel = appLabel)
        }.sortedWith(compareBy<ShizukuFileEntry> { !it.isDir }.thenBy { it.name.lowercase(Locale.ROOT) })
    }

    suspend fun copyViaShizukuToLocal(
        saf: SafBridge,
        remotePath: String,
        destFile: File,
    ) = withContext(Dispatchers.IO) {
        val escaped = remotePath.replace("'", "'\"'\"'")
        val proc = startShizukuProcess(arrayOf("sh", "-c", "cat '$escaped'"), "/")
        try {
            val tmp = File.createTempFile("shizuku_dl_", ".tmp")
            try {
                proc.inputStream.use { inp -> FileOutputStream(tmp).use { out -> inp.copyTo(out) } }
                val code = proc.waitFor()
                if (code != 0) throw IllegalStateException("Gagal membaca lewat Shizuku (kode $code)")
                tmp.inputStream().use { inp -> saf.openOutput(destFile).use { out -> inp.copyTo(out) } }
            } finally {
                tmp.delete()
            }
        } finally {
            runCatching { proc.destroy() }
        }
    }
}
