package com.nexfm.engine

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

data class Hit(val file: File, val line: Int, val preview: String)

object SearchEngine {
    private const val MAX_LINE = 16 * 1024

    /** line = 0 berarti cocok di nama file. Hasil keluar bertahap. */
    fun search(root: File, query: String, inContent: Boolean, ignoreCase: Boolean = true): Flow<Hit> = flow {
        if (query.isEmpty()) return@flow
        val stack = ArrayDeque<File>().apply { add(root) }
        while (stack.isNotEmpty()) {
            checkCancel()
            val f = stack.removeLast()
            if (Files.isSymbolicLink(f.toPath())) continue
            if (f.name.contains(query, ignoreCase)) emit(Hit(f, 0, f.name))
            if (f.isDirectory) f.listFiles()?.forEach { stack.add(it) }
            else if (inContent) try { grep(f, query, ignoreCase) } catch (_: IOException) { }
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun FlowCollector<Hit>.grep(f: File, query: String, ignoreCase: Boolean) {
        f.inputStream().buffered(BUF).use { input ->
            input.mark(4096)
            val head = ByteArray(4096)
            val n = input.read(head)
            if (n <= 0 || (0 until n).any { head[it] == 0.toByte() }) return // lewati biner
            input.reset()
            val reader = input.reader(Charsets.UTF_8)
            val chunk = CharArray(8192)
            val line = StringBuilder()
            var number = 1
            suspend fun test() {
                val at = line.indexOf(query, 0, ignoreCase)
                if (at >= 0) emit(Hit(f, number, line.substring(maxOf(0, at - 40), minOf(line.length, at + query.length + 80))))
            }
            while (true) {
                checkCancel()
                val read = reader.read(chunk)
                if (read < 0) break
                for (i in 0 until read) {
                    val c = chunk[i]
                    if (c == '\n') { test(); line.setLength(0); number++ }
                    else {
                        line.append(c)
                        if (line.length >= MAX_LINE) { // baris raksasa: uji per potongan, simpan tumpang tindih
                            test()
                            line.delete(0, line.length - minOf(query.length - 1, MAX_LINE / 2))
                        }
                    }
                }
            }
            if (line.isNotEmpty()) test()
        }
    }
}
