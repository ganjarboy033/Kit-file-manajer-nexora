package com.nexfm.mp

import android.content.Context
import android.text.format.Formatter
import com.nexfm.SafBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

data class HttpServerUiState(
    val running: Boolean = false,
    val port: Int = 8080,
    val rootPath: String = "/storage/emulated/0",
    val readOnly: Boolean = false,
    val urls: List<String> = emptyList(),
    val requestCount: Int = 0,
    val logs: List<String> = emptyList(),
    val error: String? = null,
)

object HttpFileServerEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(HttpServerUiState())
    val state: StateFlow<HttpServerUiState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    fun start(context: Context, rootDir: File, port: Int, readOnly: Boolean) {
        stop()
        val saf = SafBridge(context.applicationContext)
        runCatching {
            val sock = ServerSocket(port.coerceIn(1024, 65535))
            serverSocket = sock
            val urls = collectLanUrls(sock.localPort)
            _state.value = HttpServerUiState(
                running = true,
                port = sock.localPort,
                rootPath = rootDir.absolutePath,
                readOnly = readOnly,
                urls = urls,
                requestCount = 0,
                logs = listOf("Server HTTP dimulai di port ${sock.localPort} (root: ${rootDir.absolutePath})"),
                error = null,
            )
            acceptJob = scope.launch {
                while (!sock.isClosed) {
                    try {
                        val client = sock.accept()
                        launch { handleClient(context.applicationContext, saf, client, rootDir, readOnly) }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        }.onFailure { err ->
            _state.update { it.copy(running = false, error = "Gagal memulai server: ${err.message}") }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _state.update {
            if (it.running) it.copy(running = false, logs = (listOf("Server dihentikan") + it.logs).take(60))
            else it.copy(running = false)
        }
    }

    private fun log(line: String) {
        _state.update { st ->
            st.copy(
                requestCount = st.requestCount + 1,
                logs = (listOf(line) + st.logs).take(60),
            )
        }
    }

    private fun handleClient(context: Context, saf: SafBridge, socket: Socket, rootDir: File, readOnly: Boolean) {
        socket.use { s ->
            s.soTimeout = 20_000
            val inp = BufferedInputStream(s.getInputStream())
            val out = s.getOutputStream()

            val requestLine = readAsciiLine(inp) ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase(Locale.ROOT)
            val rawTarget = parts[1]

            val headers = linkedMapOf<String, String>()
            while (true) {
                val h = readAsciiLine(inp) ?: break
                if (h.isEmpty()) break
                val colon = h.indexOf(':')
                if (colon > 0) {
                    headers[h.substring(0, colon).trim().lowercase(Locale.ROOT)] = h.substring(colon + 1).trim()
                }
            }

            val pathPart = URLDecoder.decode(rawTarget.substringBefore('?'), "UTF-8")
            val queryPart = rawTarget.substringAfter('?', "")
            val resolved = resolveUnderRoot(rootDir, pathPart) ?: run {
                sendText(out, 403, "Forbidden", "Akses jalur ditolak")
                return
            }

            log("$method $pathPart (${s.inetAddress.hostAddress})")

            when (method) {
                "GET" -> {
                    if (resolved.isDirectory) {
                        val html = buildDirectoryHtml(context, rootDir, resolved, readOnly)
                        sendBytes(out, 200, "OK", "text/html; charset=utf-8", html.toByteArray(Charsets.UTF_8))
                    } else if (resolved.isFile) {
                        val downloadFlag = queryPart.contains("dl=1")
                        sendFile(out, resolved, downloadFlag)
                    } else {
                        sendText(out, 404, "Not Found", "Berkas tidak ditemukan: $pathPart")
                    }
                }
                "POST" -> {
                    if (readOnly) {
                        sendText(out, 403, "Forbidden", "Server dalam mode Baca Saja")
                        return
                    }
                    val contentType = headers["content-type"].orEmpty()
                    val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
                    if (contentType.contains("multipart/form-data") && contentLength in 1..32_000_000) {
                        val boundary = contentType.substringAfter("boundary=", "").trim().trim('"')
                        val body = readExactBytes(inp, contentLength)
                        val savedName = saveMultipartFile(body, boundary, if (resolved.isDirectory) resolved else rootDir, saf)
                        val redirectTo = "/" + resolved.relativeTo(rootDir).path.replace(File.separatorChar, '/')
                        val statusMsg = if (savedName != null) "Diunggah: $savedName" else "Gagal membaca berkas unggahan"
                        val html = "<html><body style='background:#12151f;color:#eef2ff;font-family:sans-serif;padding:24px'>" +
                            "<h3>$statusMsg</h3><a href='$redirectTo' style='color:#69b4ff'>Kembali ke folder</a></body></html>"
                        sendBytes(out, 200, "OK", "text/html; charset=utf-8", html.toByteArray(Charsets.UTF_8))
                    } else {
                        sendText(out, 400, "Bad Request", "Gunakan multipart/form-data (maks 32MB)")
                    }
                }
                else -> sendText(out, 405, "Method Not Allowed", "Metode $method tidak didukung")
            }
        }
    }

    private fun resolveUnderRoot(rootDir: File, reqPath: String): File? {
        val clean = reqPath.trimStart('/')
        val candidate = if (clean.isEmpty()) rootDir else File(rootDir, clean)
        val rootCan = runCatching { rootDir.canonicalPath }.getOrDefault(rootDir.absolutePath)
        val candCan = runCatching { candidate.canonicalPath }.getOrDefault(candidate.absolutePath)
        return if (candCan == rootCan || candCan.startsWith("$rootCan/")) candidate else null
    }

    private fun buildDirectoryHtml(context: Context, rootDir: File, dir: File, readOnly: Boolean): String {
        val rel = dir.relativeTo(rootDir).path.replace(File.separatorChar, '/')
        val displayPath = if (rel.isEmpty()) "/" else "/$rel"
        val items = dir.listFiles()?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() }).orEmpty()

        val sb = StringBuilder()
        sb.append("<!DOCTYPE html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>")
        sb.append("<title>GZ Manager HTTP - $displayPath</title>")
        sb.append("<style>body{background:#0f121a;color:#eef2ff;font-family:system-ui,sans-serif;margin:0;padding:16px}")
        sb.append("a{color:#7eb6ff;text-decoration:none}table{width:100%;border-collapse:collapse;margin-top:12px}")
        sb.append("td,th{padding:10px 8px;border-bottom:1px solid #232a3d;text-align:left;font-size:14px}")
        sb.append(".card{background:#171c29;border:1px solid #2a334b;border-radius:12px;padding:14px;margin-bottom:12px}</style></head><body>")
        sb.append("<div class='card'><h2>GZ Manager • Server File Wi-Fi</h2><div>Folder: <code>$displayPath</code></div>")
        if (!readOnly) {
            val action = if (rel.isEmpty()) "/" else "/$rel"
            sb.append("<form method='POST' action='$action' enctype='multipart/form-data' style='margin-top:10px'>")
            sb.append("<input type='file' name='file' required/> <button type='submit'>Unggah ke Folder Ini</button></form>")
        }
        sb.append("</div><table><tr><th>Nama</th><th>Ukuran</th><th>Aksi</th></tr>")
        if (dir != rootDir && dir.parentFile != null) {
            val parentRel = dir.parentFile!!.relativeTo(rootDir).path.replace(File.separatorChar, '/')
            val upUrl = if (parentRel.isEmpty()) "/" else "/$parentRel"
            sb.append("<tr><td colspan='3'><a href='$upUrl'>⬆ .. (Folder Induk)</a></td></tr>")
        }
        for (f in items) {
            val itemRel = f.relativeTo(rootDir).path.split(File.separatorChar).joinToString("/") {
                URLEncoder.encode(it, "UTF-8").replace("+", "%20")
            }
            val href = "/$itemRel"
            if (f.isDirectory) {
                sb.append("<tr><td>📁 <a href='$href'>${escapeHtml(f.name)}/</a></td><td>Folder</td><td><a href='$href'>Buka</a></td></tr>")
            } else {
                val sz = Formatter.formatShortFileSize(context, f.length())
                sb.append("<tr><td>📄 <a href='$href'>${escapeHtml(f.name)}</a></td><td>$sz</td><td><a href='$href?dl=1'>Unduh</a></td></tr>")
            }
        }
        sb.append("</table></body></html>")
        return sb.toString()
    }

    private fun saveMultipartFile(body: ByteArray, boundary: String, targetDir: File, saf: SafBridge): String? {
        if (boundary.isEmpty()) return null
        val marker = "--$boundary".toByteArray(Charsets.ISO_8859_1)
        val headerEndMarker = "\r\n\r\n".toByteArray(Charsets.ISO_8859_1)
        val headerEndIdx = indexOfBytes(body, headerEndMarker, 0)
        if (headerEndIdx < 0) return null
        val headerText = String(body, 0, headerEndIdx, Charsets.UTF_8)
        val fileNameMatch = Regex("""filename="([^"]+)"""").find(headerText) ?: return null
        val rawName = File(fileNameMatch.groupValues[1]).name
        if (rawName.isBlank()) return null

        val dataStart = headerEndIdx + 4
        val nextBoundaryIdx = indexOfBytes(body, marker, dataStart)
        val dataEnd = if (nextBoundaryIdx > dataStart + 2) nextBoundaryIdx - 2 else body.size
        if (dataEnd <= dataStart) return null

        val destFile = File(targetDir, rawName)
        saf.openOutput(destFile).use { out ->
            out.write(body, dataStart, dataEnd - dataStart)
        }
        return rawName
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray, start: Int): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        outer@ for (i in start..(haystack.size - needle.size)) {
            for (j in needle.indices) {
                if (haystack[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun sendFile(out: OutputStream, file: File, asAttachment: Boolean) {
        val len = file.length()
        val disp = if (asAttachment) "attachment; filename=\"${file.name}\"" else "inline"
        val hdr = "HTTP/1.1 200 OK\r\n" +
            "Content-Type: application/octet-stream\r\n" +
            "Content-Disposition: $disp\r\n" +
            "Content-Length: $len\r\n" +
            "Connection: close\r\n\r\n"
        out.write(hdr.toByteArray(Charsets.US_ASCII))
        FileInputStream(file).use { inp ->
            val buf = ByteArray(32 * 1024)
            while (true) {
                val r = inp.read(buf)
                if (r <= 0) break
                out.write(buf, 0, r)
            }
        }
        out.flush()
    }

    private fun sendText(out: OutputStream, code: Int, reason: String, text: String) {
        sendBytes(out, code, reason, "text/plain; charset=utf-8", text.toByteArray(Charsets.UTF_8))
    }

    private fun sendBytes(out: OutputStream, code: Int, reason: String, mime: String, bytes: ByteArray) {
        val hdr = "HTTP/1.1 $code $reason\r\n" +
            "Content-Type: $mime\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(hdr.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun readAsciiLine(inp: InputStream): String? {
        val bos = ByteArrayOutputStream()
        var b = inp.read()
        if (b == -1) return null
        while (b != -1 && b != '\n'.code) {
            if (b != '\r'.code) bos.write(b)
            b = inp.read()
        }
        return String(bos.toByteArray(), Charsets.UTF_8)
    }

    private fun readExactBytes(inp: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var pos = 0
        while (pos < count) {
            val r = inp.read(out, pos, count - pos)
            if (r <= 0) break
            pos += r
        }
        return if (pos == count) out else out.copyOf(pos)
    }

    private fun escapeHtml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    private fun collectLanUrls(port: Int): List<String> {
        val urls = mutableListOf<String>()
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces()
            while (ifaces.hasMoreElements()) {
                val nif = ifaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        urls.add("http://${addr.hostAddress}:$port")
                    }
                }
            }
        }
        if (urls.isEmpty()) urls.add("http://127.0.0.1:$port")
        return urls
    }
}
