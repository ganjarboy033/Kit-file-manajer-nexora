package com.nexfm.mp

import com.android.tools.smali.dexlib2.DexFileFactory
import com.android.tools.smali.dexlib2.Opcodes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

enum class DiffMode(val label: String) {
    TEXT("Teks (Baris)"),
    ARCHIVE("Arsip (ZIP/APK)"),
    DEX("Struktur DEX"),
}

enum class DiffOp { EQUAL, ADD, DELETE, MODIFY }

data class TextDiffLine(
    val op: DiffOp,
    val leftLineNo: Int?,
    val rightLineNo: Int?,
    val text: String,
)

data class StructDiffItem(
    val key: String,
    val op: DiffOp,
    val leftDetail: String,
    val rightDetail: String,
)

data class DiffSummaryResult(
    val mode: DiffMode,
    val leftName: String,
    val rightName: String,
    val addedCount: Int,
    val deletedCount: Int,
    val modifiedCount: Int,
    val equalCount: Int,
    val textLines: List<TextDiffLine> = emptyList(),
    val structItems: List<StructDiffItem> = emptyList(),
    val note: String = "",
)

object DiffEngine {

    private const val MAX_TEXT_LINES = 2500

    fun suggestMode(left: File, right: File): DiffMode {
        val ln = left.name.lowercase(Locale.ROOT)
        val rn = right.name.lowercase(Locale.ROOT)
        return when {
            ln.endsWith(".dex") && rn.endsWith(".dex") -> DiffMode.DEX
            (ln.endsWith(".apk") || ln.endsWith(".zip") || ln.endsWith(".jar") || ln.endsWith(".apks") || ln.endsWith(".xapk")) &&
                (rn.endsWith(".apk") || rn.endsWith(".zip") || rn.endsWith(".jar") || rn.endsWith(".apks") || rn.endsWith(".xapk")) -> DiffMode.ARCHIVE
            else -> DiffMode.TEXT
        }
    }

    suspend fun compare(left: File, right: File, mode: DiffMode): DiffSummaryResult = withContext(Dispatchers.IO) {
        when (mode) {
            DiffMode.TEXT -> compareText(left, right)
            DiffMode.ARCHIVE -> compareArchive(left, right)
            DiffMode.DEX -> compareDex(left, right)
        }
    }

    private suspend fun compareText(left: File, right: File): DiffSummaryResult {
        val leftLinesRaw = readLinesBounded(left, MAX_TEXT_LINES)
        val rightLinesRaw = readLinesBounded(right, MAX_TEXT_LINES)
        val truncated = leftLinesRaw.second || rightLinesRaw.second
        val a = leftLinesRaw.first
        val b = rightLinesRaw.first
        val n = a.size
        val m = b.size

        // Use DP LCS when matrix fits comfortably; fallback to hash-index line sync for huge inputs
        val ops = if (n.toLong() * m.toLong() <= 1_600_000L) {
            computeLcsDiff(a, b)
        } else {
            computeFastSyncDiff(a, b)
        }

        var addCount = 0
        var delCount = 0
        var eqCount = 0
        for (line in ops) {
            currentCoroutineContext().ensureActive()
            when (line.op) {
                DiffOp.ADD -> addCount++
                DiffOp.DELETE -> delCount++
                DiffOp.EQUAL -> eqCount++
                DiffOp.MODIFY -> Unit
            }
        }
        return DiffSummaryResult(
            mode = DiffMode.TEXT,
            leftName = left.name,
            rightName = right.name,
            addedCount = addCount,
            deletedCount = delCount,
            modifiedCount = 0,
            equalCount = eqCount,
            textLines = ops,
            note = if (truncated) "Dibatasi hingga $MAX_TEXT_LINES baris pertama per file untuk menjaga kelancaran." else "",
        )
    }

    private fun readLinesBounded(file: File, maxLines: Int): Pair<List<String>, Boolean> {
        val result = ArrayList<String>(minOf(256, maxLines))
        var truncated = false
        file.bufferedReader(Charsets.UTF_8).use { br ->
            while (true) {
                val line = br.readLine() ?: break
                if (result.size >= maxLines) {
                    truncated = true
                    break
                }
                result.add(line)
            }
        }
        return result to truncated
    }

    private suspend fun computeLcsDiff(a: List<String>, b: List<String>): List<TextDiffLine> {
        val n = a.size
        val m = b.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            currentCoroutineContext().ensureActive()
            val ai = a[i]
            val row = dp[i]
            val nextRow = dp[i + 1]
            for (j in m - 1 downTo 0) {
                row[j] = if (ai == b[j]) 1 + nextRow[j + 1] else maxOf(nextRow[j], row[j + 1])
            }
        }
        val out = ArrayList<TextDiffLine>(n + m)
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                a[i] == b[j] -> {
                    out.add(TextDiffLine(DiffOp.EQUAL, i + 1, j + 1, a[i]))
                    i++; j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    out.add(TextDiffLine(DiffOp.DELETE, i + 1, null, a[i]))
                    i++
                }
                else -> {
                    out.add(TextDiffLine(DiffOp.ADD, null, j + 1, b[j]))
                    j++
                }
            }
        }
        while (i < n) {
            out.add(TextDiffLine(DiffOp.DELETE, i + 1, null, a[i]))
            i++
        }
        while (j < m) {
            out.add(TextDiffLine(DiffOp.ADD, null, j + 1, b[j]))
            j++
        }
        return out
    }

    private suspend fun computeFastSyncDiff(a: List<String>, b: List<String>): List<TextDiffLine> {
        val out = ArrayList<TextDiffLine>(a.size + b.size)
        var i = 0
        var j = 0
        while (i < a.size && j < b.size) {
            currentCoroutineContext().ensureActive()
            if (a[i] == b[j]) {
                out.add(TextDiffLine(DiffOp.EQUAL, i + 1, j + 1, a[i]))
                i++; j++
            } else {
                var matched = false
                for (look in 1..20) {
                    if (i + look < a.size && a[i + look] == b[j]) {
                        repeat(look) {
                            out.add(TextDiffLine(DiffOp.DELETE, i + 1, null, a[i]))
                            i++
                        }
                        matched = true
                        break
                    }
                    if (j + look < b.size && a[i] == b[j + look]) {
                        repeat(look) {
                            out.add(TextDiffLine(DiffOp.ADD, null, j + 1, b[j]))
                            j++
                        }
                        matched = true
                        break
                    }
                }
                if (!matched) {
                    out.add(TextDiffLine(DiffOp.DELETE, i + 1, null, a[i]))
                    out.add(TextDiffLine(DiffOp.ADD, null, j + 1, b[j]))
                    i++; j++
                }
            }
        }
        while (i < a.size) {
            out.add(TextDiffLine(DiffOp.DELETE, i + 1, null, a[i]))
            i++
        }
        while (j < b.size) {
            out.add(TextDiffLine(DiffOp.ADD, null, j + 1, b[j]))
            j++
        }
        return out
    }

    private suspend fun compareArchive(left: File, right: File): DiffSummaryResult {
        val leftMap = linkedMapOf<String, Pair<Long, Long>>() // crc, size
        val rightMap = linkedMapOf<String, Pair<Long, Long>>()
        ZipFile(left).use { z ->
            val en = z.entries()
            while (en.hasMoreElements()) {
                currentCoroutineContext().ensureActive()
                val e = en.nextElement()
                if (!e.isDirectory) leftMap[e.name] = e.crc to e.size
            }
        }
        ZipFile(right).use { z ->
            val en = z.entries()
            while (en.hasMoreElements()) {
                currentCoroutineContext().ensureActive()
                val e = en.nextElement()
                if (!e.isDirectory) rightMap[e.name] = e.crc to e.size
            }
        }

        val allKeys = (leftMap.keys + rightMap.keys).toSortedSet()
        val items = ArrayList<StructDiffItem>(allKeys.size)
        var add = 0; var del = 0; var mod = 0; var eq = 0
        for (k in allKeys) {
            currentCoroutineContext().ensureActive()
            val l = leftMap[k]
            val r = rightMap[k]
            when {
                l == null && r != null -> {
                    add++
                    items.add(StructDiffItem(k, DiffOp.ADD, "-", "${r.second} B (CRC ${r.first.toString(16)})"))
                }
                l != null && r == null -> {
                    del++
                    items.add(StructDiffItem(k, DiffOp.DELETE, "${l.second} B (CRC ${l.first.toString(16)})", "-"))
                }
                l != null && r != null && l != r -> {
                    mod++
                    items.add(
                        StructDiffItem(
                            k,
                            DiffOp.MODIFY,
                            "${l.second} B (${l.first.toString(16)})",
                            "${r.second} B (${r.first.toString(16)})",
                        ),
                    )
                }
                else -> {
                    eq++
                    items.add(StructDiffItem(k, DiffOp.EQUAL, "${l?.second ?: 0} B", "${r?.second ?: 0} B"))
                }
            }
        }
        return DiffSummaryResult(
            mode = DiffMode.ARCHIVE,
            leftName = left.name,
            rightName = right.name,
            addedCount = add,
            deletedCount = del,
            modifiedCount = mod,
            equalCount = eq,
            structItems = items,
        )
    }

    private suspend fun compareDex(left: File, right: File): DiffSummaryResult {
        val opcodes = Opcodes.getDefault()
        val leftClasses = collectDexSignatures(left, opcodes)
        val rightClasses = collectDexSignatures(right, opcodes)
        val allKeys = (leftClasses.keys + rightClasses.keys).toSortedSet()
        val items = ArrayList<StructDiffItem>(allKeys.size)
        var add = 0; var del = 0; var mod = 0; var eq = 0
        for (k in allKeys) {
            currentCoroutineContext().ensureActive()
            val l = leftClasses[k]
            val r = rightClasses[k]
            when {
                l == null && r != null -> {
                    add++
                    items.add(StructDiffItem(k, DiffOp.ADD, "-", r))
                }
                l != null && r == null -> {
                    del++
                    items.add(StructDiffItem(k, DiffOp.DELETE, l, "-"))
                }
                l != null && r != null && l != r -> {
                    mod++
                    items.add(StructDiffItem(k, DiffOp.MODIFY, l, r))
                }
                else -> {
                    eq++
                    items.add(StructDiffItem(k, DiffOp.EQUAL, l ?: "", r ?: ""))
                }
            }
        }
        return DiffSummaryResult(
            mode = DiffMode.DEX,
            leftName = left.name,
            rightName = right.name,
            addedCount = add,
            deletedCount = del,
            modifiedCount = mod,
            equalCount = eq,
            structItems = items,
        )
    }

    private suspend fun collectDexSignatures(file: File, opcodes: Opcodes): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val container = DexFileFactory.loadDexContainer(file, opcodes)
        for (entryName in container.dexEntryNames.sorted()) {
            currentCoroutineContext().ensureActive()
            val dex = container.getEntry(entryName)?.dexFile ?: continue
            for (cls in dex.classes) {
                currentCoroutineContext().ensureActive()
                val clsName = DexArscEngine.descriptorToClassName(cls.type)
                val methodsSig = cls.methods.map { "${it.name}(${it.parameterTypes.size}):${it.returnType}" }.sorted().joinToString(",")
                val sig = "${cls.methods.count()}M / ${cls.fields.count()}F | hash=${methodsSig.hashCode()}"
                out["$entryName :: $clsName"] = sig
            }
        }
        return out
    }
}
