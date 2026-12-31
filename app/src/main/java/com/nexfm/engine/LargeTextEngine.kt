package com.nexfm.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.OutputStream
import java.io.RandomAccessFile

data class Line(val text: String, val truncated: Boolean)

/**
 * Editor file besar (UTF-8). Indeks jarang: 1 offset per 128 baris.
 * Edit disimpan sebagai piece table berbasis baris, file asli tidak dimuat ke RAM.
 */
class LargeTextEngine private constructor(private val file: File) : Closeable {
    private sealed class Piece { abstract val count: Int }
    private data class Orig(val first: Int, override val count: Int) : Piece()
    private data class Added(val lines: List<String>) : Piece() { override val count get() = lines.size }

    private val step = 128
    private val maxLine = 64 * 1024
    private var raf = RandomAccessFile(file, "r")
    private var marks = LongArray(1024)
    private var origLines = 0
    private var endsWithNewline = true
    private var eol = "\n"
    private var pieces = listOf<Piece>()
    private val undo = ArrayDeque<List<Piece>>()
    private val redo = ArrayDeque<List<Piece>>()
    private val lock = Mutex()

    var lineCount = 0
        private set

    companion object {
        suspend fun open(file: File): LargeTextEngine = withContext(Dispatchers.IO) {
            val e = LargeTextEngine(file)
            try { e.index(); e } catch (t: Throwable) { e.close(); throw t }
        }
    }

    private suspend fun index() {
        val buf = ByteArray(BUF)
        var pos = 0L
        var lines = 0
        var prev = 0
        var lineStart = true
        var eolKnown = false
        raf.seek(0)
        while (true) {
            checkCancel()
            val n = raf.read(buf)
            if (n < 0) break
            for (i in 0 until n) {
                if (lineStart) {
                    if (lines % step == 0) {
                        val m = lines / step
                        if (m >= marks.size) marks = marks.copyOf(marks.size * 2)
                        marks[m] = pos + i
                    }
                    lines++
                    lineStart = false
                }
                val b = buf[i].toInt()
                if (b == 10) {
                    lineStart = true
                    if (!eolKnown) { eol = if (prev == 13) "\r\n" else "\n"; eolKnown = true }
                }
                prev = b
            }
            pos += n
        }
        endsWithNewline = pos == 0L || prev == 10
        origLines = lines
        lineCount = lines
        pieces = if (lines > 0) listOf(Orig(0, lines)) else emptyList()
    }

    private fun offsetOf(line: Int): Long {
        if (origLines <= 0 || line <= 0) return 0L
        if (line >= origLines) return raf.length()
        val markIdx = (line / step).coerceIn(0, marks.lastIndex)
        var pos = marks[markIdx]
        var left = line % step
        val buf = ByteArray(16 * 1024)
        raf.seek(pos)
        while (left > 0) {
            val n = raf.read(buf)
            if (n < 0) break
            for (i in 0 until n) if (buf[i].toInt() == 10 && --left == 0) return pos + i + 1
            pos += n
        }
        return pos
    }

    private fun readOrig(first: Int, count: Int, out: MutableList<Line>) {
        if (count <= 0 || raf.length() == 0L) return
        raf.seek(offsetOf(first))
        val input = FileInputStream(raf.fd).buffered(64 * 1024) // fd milik raf, jangan ditutup
        val line = ByteArrayOutputStream()
        repeat(count) {
            line.reset()
            var cut = false
            while (true) {
                val b = input.read()
                if (b < 0 || b == 10) break
                if (line.size() < maxLine) line.write(b) else cut = true
            }
            out += Line(line.toString("UTF-8").removeSuffix("\r"), cut)
        }
    }

    private fun readLines(start: Int, count: Int): List<Line> {
        val out = ArrayList<Line>()
        var base = 0
        val end = start + count
        for (p in pieces) {
            val from = maxOf(start, base)
            val to = minOf(end, base + p.count)
            if (from < to) when (p) {
                is Orig -> readOrig(p.first + from - base, to - from, out)
                is Added -> p.lines.subList(from - base, to - base).forEach { out += Line(it, false) }
            }
            base += p.count
            if (base >= end) break
        }
        return out
    }

    /** Untuk LazyColumn: ambil jendela baris yang terlihat saja. */
    suspend fun lines(start: Int, count: Int): List<Line> =
        withContext(Dispatchers.IO) { lock.withLock { readLines(start, count) } }

    /** Insert (removeCount = 0), hapus (newLines kosong), atau ganti. */
    suspend fun replace(start: Int, removeCount: Int, newLines: List<String>) = withContext(Dispatchers.IO) {
        lock.withLock {
            require(start >= 0 && removeCount >= 0 && start + removeCount <= lineCount) { "Rentang tidak valid" }
            var i = start
            while (i < start + removeCount) {
                val chunk = readLines(i, minOf(500, start + removeCount - i))
                require(chunk.none { it.truncated }) { "Baris terlalu panjang untuk diedit" }
                i += chunk.size
            }
            val next = ArrayList<Piece>()
            next += slice(0, start)
            if (newLines.isNotEmpty()) next += Added(newLines.toList())
            next += slice(start + removeCount, lineCount)
            undo.addLast(pieces)
            if (undo.size > 200) undo.removeFirst()
            redo.clear()
            apply(next)
        }
    }

    private fun slice(from: Int, to: Int): List<Piece> {
        val out = ArrayList<Piece>()
        var base = 0
        for (p in pieces) {
            val a = maxOf(from, base) - base
            val b = minOf(to, base + p.count) - base
            if (a < b) out += when (p) {
                is Orig -> Orig(p.first + a, b - a)
                is Added -> Added(p.lines.subList(a, b).toList())
            }
            base += p.count
        }
        return out
    }

    private fun apply(next: List<Piece>) { pieces = next; lineCount = next.sumOf { it.count } }

    suspend fun undo() = lock.withLock {
        undo.removeLastOrNull()?.let { redo.addLast(pieces); apply(it) }
    }

    suspend fun redo() = lock.withLock {
        redo.removeLastOrNull()?.let { undo.addLast(pieces); apply(it) }
    }

    /** Tulis ke .part lalu atomic replace. Engine harus dibuka ulang setelahnya. */
    suspend fun saveAndClose() = withContext(Dispatchers.IO) {
        lock.withLock {
            checkFreeSpace(file.parentFile, file.length())
            val tmp = tempBeside(file)
            try {
                tmp.outputStream().use { fos ->
                    val out = BufferedOutputStream(fos, BUF)
                    write(out)
                    out.flush()
                    fos.fd.sync()
                }
                atomicReplace(tmp, file)
                raf.close()
            } finally {
                tmp.delete()
            }
        }
    }

    private suspend fun write(out: OutputStream) {
        val buf = ByteArray(BUF)
        pieces.forEachIndexed { index, p ->
            val last = index == pieces.lastIndex
            when (p) {
                is Orig -> {
                    val from = offsetOf(p.first)
                    val to = offsetOf(p.first + p.count)
                    raf.seek(from)
                    var left = to - from
                    while (left > 0) {
                        checkCancel()
                        val n = raf.read(buf, 0, minOf(left, buf.size.toLong()).toInt())
                        if (n < 0) throw IOException("File berubah saat disimpan")
                        out.write(buf, 0, n)
                        left -= n
                    }
                    // baris terakhir asli tanpa newline, tapi masih ada isi sesudahnya
                    if (!last && p.first + p.count == origLines && !endsWithNewline) out.write(eol.toByteArray())
                }
                is Added -> p.lines.forEachIndexed { i, s ->
                    checkCancel()
                    out.write(s.toByteArray())
                    if (!(last && i == p.lines.lastIndex && !endsWithNewline)) out.write(eol.toByteArray())
                }
            }
        }
    }

    override fun close() = raf.close()
}
