package com.nexfm.mp

import android.content.Context
import android.util.Base64
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.nexfm.SafBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPReply
import org.apache.commons.net.ftp.FTPSClient
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.EnumSet
import java.util.Locale
import java.util.Properties
import java.util.TimeZone
import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.xml.parsers.DocumentBuilderFactory

enum class RemoteProtocol(val label: String, val defaultPort: Int) {
    FTP("FTP", 21),
    FTPS("FTPS (TLS)", 21),
    SFTP("SFTP (SSH)", 22),
    SMB("SMB / Windows LAN", 445),
    WEBDAV("WebDAV (HTTP/S)", 80),
    S3_R2("S3 / Cloudflare R2", 443),
}

data class NetworkProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val protocol: RemoteProtocol,
    val host: String,
    val port: Int = protocol.defaultPort,
    val username: String = "",
    val password: String = "",
    val basePath: String = "/",
    val region: String = "auto",
    val bucket: String = "",
    val useTls: Boolean = false,
    val saveSecret: Boolean = true,
)

data class RemoteEntry(
    val name: String,
    val path: String,
    val isDir: Boolean,
    val size: Long,
    val modifiedMs: Long,
    val permissions: String = "",
)

class NetworkProfileStore(context: Context) {
    private val sp = context.getSharedPreferences("nexfm_net_profiles", Context.MODE_PRIVATE)

    fun loadAll(): List<NetworkProfile> {
        val raw = sp.getString("profiles", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val proto = RemoteProtocol.entries.firstOrNull { it.name == o.optString("protocol") } ?: RemoteProtocol.FTP
                NetworkProfile(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    name = o.optString("name", o.optString("host")),
                    protocol = proto,
                    host = o.optString("host"),
                    port = o.optInt("port", proto.defaultPort),
                    username = o.optString("username"),
                    password = o.optString("password"),
                    basePath = o.optString("basePath", "/"),
                    region = o.optString("region", "auto"),
                    bucket = o.optString("bucket", ""),
                    useTls = o.optBoolean("useTls", false),
                    saveSecret = o.optBoolean("saveSecret", true),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun upsert(profile: NetworkProfile): List<NetworkProfile> {
        val list = loadAll().toMutableList()
        val stored = if (profile.saveSecret) profile else profile.copy(password = "")
        val idx = list.indexOfFirst { it.id == stored.id }
        if (idx >= 0) list[idx] = stored else list.add(0, stored)
        saveList(list)
        return list
    }

    fun delete(id: String): List<NetworkProfile> {
        val list = loadAll().filterNot { it.id == id }
        saveList(list)
        return list
    }

    private fun saveList(list: List<NetworkProfile>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("protocol", p.protocol.name)
                    put("host", p.host)
                    put("port", p.port)
                    put("username", p.username)
                    put("password", if (p.saveSecret) p.password else "")
                    put("basePath", p.basePath)
                    put("region", p.region)
                    put("bucket", p.bucket)
                    put("useTls", p.useTls)
                    put("saveSecret", p.saveSecret)
                },
            )
        }
        sp.edit().putString("profiles", arr.toString()).apply()
    }
}

interface RemoteFsClient : Closeable {
    fun list(remotePath: String): List<RemoteEntry>
    fun download(remotePath: String, out: OutputStream, onBytes: (Long) -> Unit)
    fun upload(localInput: InputStream, remotePath: String, onBytes: (Long) -> Unit)
    fun mkdir(remotePath: String)
    fun delete(entry: RemoteEntry)
    fun rename(entry: RemoteEntry, newName: String)
}

object NetworkEngine {

    suspend fun testConnection(profile: NetworkProfile): String = withContext(Dispatchers.IO) {
        openClient(profile).use { client ->
            val start = profile.basePath.ifBlank { "/" }
            val items = client.list(start)
            "Terhubung (${profile.protocol.label}) • ${items.size} item di $start"
        }
    }

    suspend fun listDirectory(profile: NetworkProfile, path: String): List<RemoteEntry> = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        openClient(profile).use { it.list(path) }
    }

    suspend fun downloadFile(
        profile: NetworkProfile,
        entry: RemoteEntry,
        destFile: File,
        saf: SafBridge,
        onBytes: (Long) -> Unit = {},
    ): File = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        openClient(profile).use { client ->
            saf.openOutput(destFile).use { out ->
                client.download(entry.path, out, onBytes)
            }
        }
        destFile
    }

    suspend fun uploadFile(
        profile: NetworkProfile,
        localFile: File,
        remoteDir: String,
        saf: SafBridge,
        onBytes: (Long) -> Unit = {},
    ) = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val cleanDir = if (remoteDir.endsWith("/")) remoteDir else "$remoteDir/"
        val remoteTarget = cleanDir + localFile.name
        openClient(profile).use { client ->
            saf.openInput(localFile).use { inp ->
                client.upload(inp, remoteTarget, onBytes)
            }
        }
    }

    suspend fun createDir(profile: NetworkProfile, parentDir: String, folderName: String) = withContext(Dispatchers.IO) {
        val cleanDir = if (parentDir.endsWith("/")) parentDir else "$parentDir/"
        openClient(profile).use { it.mkdir(cleanDir + folderName) }
    }

    suspend fun deleteEntry(profile: NetworkProfile, entry: RemoteEntry) = withContext(Dispatchers.IO) {
        openClient(profile).use { it.delete(entry) }
    }

    suspend fun renameEntry(profile: NetworkProfile, entry: RemoteEntry, newName: String) = withContext(Dispatchers.IO) {
        openClient(profile).use { it.rename(entry, newName) }
    }

    private fun openClient(profile: NetworkProfile): RemoteFsClient = when (profile.protocol) {
        RemoteProtocol.FTP, RemoteProtocol.FTPS -> FtpRemoteClient(profile)
        RemoteProtocol.SFTP -> SftpRemoteClient(profile)
        RemoteProtocol.SMB -> SmbRemoteClient(profile)
        RemoteProtocol.WEBDAV -> WebDavRemoteClient(profile)
        RemoteProtocol.S3_R2 -> S3RemoteClient(profile)
    }

    private class FtpRemoteClient(profile: NetworkProfile) : RemoteFsClient {
        private val ftp: FTPClient = if (profile.protocol == RemoteProtocol.FTPS || profile.useTls) {
            FTPSClient("TLS", false)
        } else {
            FTPClient()
        }

        init {
            ftp.controlEncoding = "UTF-8"
            ftp.connectTimeout = 10_000
            ftp.connect(profile.host.trim(), profile.port)
            if (!FTPReply.isPositiveCompletion(ftp.replyCode)) {
                throw IllegalStateException("FTP ditolak server: ${ftp.replyString}")
            }
            val user = profile.username.ifBlank { "anonymous" }
            if (!ftp.login(user, profile.password)) {
                throw IllegalStateException("Login FTP gagal untuk $user")
            }
            if (ftp is FTPSClient) {
                ftp.execPBSZ(0)
                ftp.execPROT("P")
            }
            ftp.enterLocalPassiveMode()
            ftp.setFileType(FTP.BINARY_FILE_TYPE)
        }

        override fun list(remotePath: String): List<RemoteEntry> {
            val norm = remotePath.ifBlank { "/" }
            val files = ftp.listFiles(norm)
            val prefix = if (norm.endsWith("/")) norm else "$norm/"
            return files.filter { it.name != "." && it.name != ".." }.map { f ->
                RemoteEntry(
                    name = f.name,
                    path = prefix + f.name,
                    isDir = f.isDirectory,
                    size = f.size.coerceAtLeast(0L),
                    modifiedMs = f.timestamp?.timeInMillis ?: 0L,
                    permissions = f.rawListing?.substringBefore(' ') ?: "",
                )
            }.sortedWith(compareBy<RemoteEntry> { !it.isDir }.thenBy { it.name.lowercase() })
        }

        override fun download(remotePath: String, out: OutputStream, onBytes: (Long) -> Unit) {
            val inp = ftp.retrieveFileStream(remotePath) ?: throw IllegalStateException("Gagal mengunduh $remotePath (${ftp.replyString})")
            inp.use { stream ->
                copyWithProgress(stream, out, onBytes)
            }
            if (!ftp.completePendingCommand()) {
                throw IllegalStateException("Transfer FTP tidak selesai: ${ftp.replyString}")
            }
        }

        override fun upload(localInput: InputStream, remotePath: String, onBytes: (Long) -> Unit) {
            val out = ftp.storeFileStream(remotePath) ?: throw IllegalStateException("Gagal mengunggah ke $remotePath (${ftp.replyString})")
            out.use { stream ->
                copyWithProgress(localInput, stream, onBytes)
            }
            if (!ftp.completePendingCommand()) {
                throw IllegalStateException("Unggah FTP tidak selesai: ${ftp.replyString}")
            }
        }

        override fun mkdir(remotePath: String) {
            if (!ftp.makeDirectory(remotePath)) {
                throw IllegalStateException("Gagal membuat folder: ${ftp.replyString}")
            }
        }

        override fun delete(entry: RemoteEntry) {
            val ok = if (entry.isDir) ftp.removeDirectory(entry.path) else ftp.deleteFile(entry.path)
            if (!ok) throw IllegalStateException("Gagal menghapus ${entry.name}: ${ftp.replyString}")
        }

        override fun rename(entry: RemoteEntry, newName: String) {
            val parent = entry.path.substringBeforeLast('/', "")
            val dest = if (parent.isEmpty()) "/$newName" else "$parent/$newName"
            if (!ftp.rename(entry.path, dest)) {
                throw IllegalStateException("Gagal mengganti nama: ${ftp.replyString}")
            }
        }

        override fun close() {
            runCatching { if (ftp.isConnected) { ftp.logout(); ftp.disconnect() } }
        }
    }

    private class SftpRemoteClient(profile: NetworkProfile) : RemoteFsClient {
        private val session = JSch().getSession(profile.username.ifBlank { "root" }, profile.host.trim(), profile.port).apply {
            if (profile.password.isNotEmpty()) setPassword(profile.password)
            val cfg = Properties()
            cfg["StrictHostKeyChecking"] = "no"
            setConfig(cfg)
            timeout = 10_000
            connect(10_000)
        }
        private val sftp: ChannelSftp = (session.openChannel("sftp") as ChannelSftp).apply {
            connect(10_000)
        }

        override fun list(remotePath: String): List<RemoteEntry> {
            val norm = remotePath.ifBlank { "/" }
            val prefix = if (norm.endsWith("/")) norm else "$norm/"
            @Suppress("UNCHECKED_CAST")
            val entries = sftp.ls(norm) as java.util.Vector<ChannelSftp.LsEntry>
            return entries.filter { it.filename != "." && it.filename != ".." }.map { e ->
                RemoteEntry(
                    name = e.filename,
                    path = prefix + e.filename,
                    isDir = e.attrs.isDir,
                    size = e.attrs.size.coerceAtLeast(0L),
                    modifiedMs = e.attrs.mTime.toLong() * 1000L,
                    permissions = e.attrs.permissionsString ?: "",
                )
            }.sortedWith(compareBy<RemoteEntry> { !it.isDir }.thenBy { it.name.lowercase() })
        }

        override fun download(remotePath: String, out: OutputStream, onBytes: (Long) -> Unit) {
            sftp.get(remotePath).use { inp -> copyWithProgress(inp, out, onBytes) }
        }

        override fun upload(localInput: InputStream, remotePath: String, onBytes: (Long) -> Unit) {
            sftp.put(remotePath).use { out -> copyWithProgress(localInput, out, onBytes) }
        }

        override fun mkdir(remotePath: String) {
            sftp.mkdir(remotePath)
        }

        override fun delete(entry: RemoteEntry) {
            if (entry.isDir) sftp.rmdir(entry.path) else sftp.rm(entry.path)
        }

        override fun rename(entry: RemoteEntry, newName: String) {
            val parent = entry.path.substringBeforeLast('/', "")
            val dest = if (parent.isEmpty()) "/$newName" else "$parent/$newName"
            sftp.rename(entry.path, dest)
        }

        override fun close() {
            runCatching { sftp.disconnect() }
            runCatching { session.disconnect() }
        }
    }

    private class SmbRemoteClient(profile: NetworkProfile) : RemoteFsClient {
        private val client = SMBClient()
        private val conn = client.connect(profile.host.trim(), profile.port)
        private val session = conn.authenticate(
            if (profile.username.isBlank()) AuthenticationContext.anonymous()
            else AuthenticationContext(profile.username, profile.password.toCharArray(), null),
        )

        private fun splitShareAndSub(path: String): Pair<String, String> {
            val trimmed = path.trim('/').replace('\\', '/')
            if (trimmed.isEmpty()) {
                throw IllegalArgumentException("Untuk SMB, cantumkan nama Share di Awal Path (contoh: /Shared)")
            }
            val slash = trimmed.indexOf('/')
            return if (slash < 0) trimmed to "" else trimmed.substring(0, slash) to trimmed.substring(slash + 1).replace('/', '\\')
        }

        override fun list(remotePath: String): List<RemoteEntry> {
            val (shareName, subPath) = splitShareAndSub(remotePath)
            val share = session.connectShare(shareName) as? DiskShare
                ?: throw IllegalStateException("Share '$shareName' bukan DiskShare")
            share.use { ds ->
                val list = ds.list(subPath)
                val baseDisplay = "/$shareName" + if (subPath.isEmpty()) "" else "/${subPath.replace('\\', '/')}"
                return list.filter { it.fileName != "." && it.fileName != ".." }.map { item ->
                    val isDir = (item.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                    RemoteEntry(
                        name = item.fileName,
                        path = "$baseDisplay/${item.fileName}",
                        isDir = isDir,
                        size = item.endOfFile.coerceAtLeast(0L),
                        modifiedMs = item.lastWriteTime.toEpochMillis(),
                    )
                }.sortedWith(compareBy<RemoteEntry> { !it.isDir }.thenBy { it.name.lowercase() })
            }
        }

        override fun download(remotePath: String, out: OutputStream, onBytes: (Long) -> Unit) {
            val (shareName, subPath) = splitShareAndSub(remotePath)
            val ds = session.connectShare(shareName) as DiskShare
            ds.use { share ->
                share.openFile(
                    subPath,
                    EnumSet.of(AccessMask.GENERIC_READ),
                    null,
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OPEN,
                    null,
                ).use { f ->
                    f.inputStream.use { inp -> copyWithProgress(inp, out, onBytes) }
                }
            }
        }

        override fun upload(localInput: InputStream, remotePath: String, onBytes: (Long) -> Unit) {
            val (shareName, subPath) = splitShareAndSub(remotePath)
            val ds = session.connectShare(shareName) as DiskShare
            ds.use { share ->
                share.openFile(
                    subPath,
                    EnumSet.of(AccessMask.GENERIC_WRITE),
                    null,
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OVERWRITE_IF,
                    null,
                ).use { f ->
                    f.outputStream.use { out -> copyWithProgress(localInput, out, onBytes) }
                }
            }
        }

        override fun mkdir(remotePath: String) {
            val (shareName, subPath) = splitShareAndSub(remotePath)
            (session.connectShare(shareName) as DiskShare).use { it.mkdir(subPath) }
        }

        override fun delete(entry: RemoteEntry) {
            val (shareName, subPath) = splitShareAndSub(entry.path)
            (session.connectShare(shareName) as DiskShare).use { ds ->
                if (entry.isDir) ds.rmdir(subPath, true) else ds.rm(subPath)
            }
        }

        override fun rename(entry: RemoteEntry, newName: String) {
            val (shareName, subPath) = splitShareAndSub(entry.path)
            val parent = subPath.substringBeforeLast('\\', "")
            val newSub = if (parent.isEmpty()) newName else "$parent\\$newName"
            (session.connectShare(shareName) as DiskShare).use { ds ->
                val f = ds.openFile(
                    subPath,
                    EnumSet.of(AccessMask.DELETE, AccessMask.GENERIC_WRITE),
                    null,
                    SMB2ShareAccess.ALL,
                    SMB2CreateDisposition.FILE_OPEN,
                    null,
                )
                f.use { it.rename(newSub, true) }
            }
        }

        override fun close() {
            runCatching { session.close() }
            runCatching { conn.close() }
            runCatching { client.close() }
        }
    }

    private class WebDavRemoteClient(private val profile: NetworkProfile) : RemoteFsClient {
        private val scheme = if (profile.useTls || profile.port == 443) "https" else "http"
        private val baseAuthority: String = run {
            val h = profile.host.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
            if (h.contains(":")) h else "$h:${profile.port}"
        }

        private fun buildUrl(remotePath: String): String {
            val clean = if (remotePath.startsWith("/")) remotePath else "/$remotePath"
            val encodedSegments = clean.split('/').joinToString("/") { seg ->
                if (seg.isEmpty()) "" else URLEncoder.encode(seg, "UTF-8").replace("+", "%20")
            }
            return "$scheme://$baseAuthority$encodedSegments"
        }

        private fun openConn(urlStr: String, method: String): HttpURLConnection {
            val c = URL(urlStr).openConnection() as HttpURLConnection
            c.requestMethod = method
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            if (profile.username.isNotEmpty()) {
                val creds = "${profile.username}:${profile.password}".toByteArray(Charsets.UTF_8)
                c.setRequestProperty("Authorization", "Basic " + Base64.encodeToString(creds, Base64.NO_WRAP))
            }
            return c
        }

        override fun list(remotePath: String): List<RemoteEntry> {
            val normDir = (remotePath.ifBlank { "/" }).let { if (it.endsWith("/")) it else "$it/" }
            val conn = openConn(buildUrl(normDir), "PROPFIND")
            conn.setRequestProperty("Depth", "1")
            conn.setRequestProperty("Content-Type", "application/xml; charset=utf-8")
            conn.doOutput = true
            val body = """<?xml version="1.0" encoding="utf-8"?><D:propfind xmlns:D="DAV:"><D:allprop/></D:propfind>"""
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val xmlBytes = (if (code in 200..299) conn.inputStream else conn.errorStream)?.use { it.readBytes() } ?: ByteArray(0)
            if (code !in 200..299) {
                throw IllegalStateException("WebDAV HTTP $code: ${String(xmlBytes, Charsets.UTF_8).take(140)}")
            }

            val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))
            val responses = doc.getElementsByTagNameNS("*", "response")
            val entries = mutableListOf<RemoteEntry>()
            for (i in 0 until responses.length) {
                val el = responses.item(i) as? Element ?: continue
                val hrefRaw = el.getElementsByTagNameNS("*", "href").item(0)?.textContent?.trim().orEmpty()
                val decodedPath = runCatching { URLDecoder.decode(URL("http://localhost/${hrefRaw.trimStart('/')}").path, "UTF-8") }
                    .getOrElse { hrefRaw }
                val cleanItemPath = decodedPath.trimEnd('/')
                val cleanSelf = normDir.trimEnd('/')
                if (cleanItemPath == cleanSelf || cleanItemPath.isEmpty()) continue
                val isDir = hrefRaw.endsWith("/") || el.getElementsByTagNameNS("*", "collection").length > 0
                val sizeStr = el.getElementsByTagNameNS("*", "getcontentlength").item(0)?.textContent?.trim().orEmpty()
                val size = sizeStr.toLongOrNull() ?: 0L
                val name = cleanItemPath.substringAfterLast('/')
                entries.add(RemoteEntry(name = name, path = cleanItemPath, isDir = isDir, size = size, modifiedMs = 0L))
            }
            return entries.sortedWith(compareBy<RemoteEntry> { !it.isDir }.thenBy { it.name.lowercase() })
        }

        override fun download(remotePath: String, out: OutputStream, onBytes: (Long) -> Unit) {
            val conn = openConn(buildUrl(remotePath), "GET")
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("WebDAV GET gagal (HTTP $code)")
            conn.inputStream.use { inp -> copyWithProgress(inp, out, onBytes) }
        }

        override fun upload(localInput: InputStream, remotePath: String, onBytes: (Long) -> Unit) {
            val conn = openConn(buildUrl(remotePath), "PUT")
            conn.doOutput = true
            conn.setChunkedStreamingMode(64 * 1024)
            conn.outputStream.use { out -> copyWithProgress(localInput, out, onBytes) }
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("WebDAV PUT gagal (HTTP $code)")
        }

        override fun mkdir(remotePath: String) {
            val code = openConn(buildUrl(remotePath), "MKCOL").responseCode
            if (code !in 200..299) throw IllegalStateException("WebDAV MKCOL gagal (HTTP $code)")
        }

        override fun delete(entry: RemoteEntry) {
            val code = openConn(buildUrl(entry.path), "DELETE").responseCode
            if (code !in 200..299) throw IllegalStateException("WebDAV DELETE gagal (HTTP $code)")
        }

        override fun rename(entry: RemoteEntry, newName: String) {
            val parent = entry.path.substringBeforeLast('/', "")
            val dest = if (parent.isEmpty()) "/$newName" else "$parent/$newName"
            val conn = openConn(buildUrl(entry.path), "MOVE")
            conn.setRequestProperty("Destination", buildUrl(dest))
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("WebDAV MOVE gagal (HTTP $code)")
        }

        override fun close() = Unit
    }

    /**
     * Klien S3 / Cloudflare R2 / MinIO dengan penandatanganan AWS Signature Version 4 (HmacSHA256)
     * menggunakan path-style endpoint: https://<host>/<bucket>/<key>
     */
    private class S3RemoteClient(private val profile: NetworkProfile) : RemoteFsClient {
        private val accessKey = profile.username.trim()
        private val secretKey = profile.password.trim()
        private val region = profile.region.trim().ifBlank { "auto" }
        private val bucket = profile.bucket.trim().trim('/')
        private val scheme = if (profile.port == 80 && !profile.useTls) "http" else "https"
        private val cleanHost: String = profile.host.trim()
            .removePrefix("https://").removePrefix("http://").trimEnd('/')
        private val authorityHost: String = if (cleanHost.contains(':') || (scheme == "https" && profile.port == 443) || (scheme == "http" && profile.port == 80)) {
            cleanHost
        } else {
            "$cleanHost:${profile.port}"
        }

        init {
            if (bucket.isEmpty()) throw IllegalArgumentException("Nama Bucket S3 / R2 wajib diisi")
            if (accessKey.isEmpty() || secretKey.isEmpty()) throw IllegalArgumentException("Access Key ID & Secret Key S3 / R2 wajib diisi")
        }

        private fun encodeUriPath(raw: String): String =
            raw.split('/').joinToString("/") { seg ->
                if (seg.isEmpty()) "" else URLEncoder.encode(seg, "UTF-8")
                    .replace("+", "%20").replace("%7E", "~")
            }

        private fun encodeQueryParam(s: String): String =
            URLEncoder.encode(s, "UTF-8").replace("+", "%20").replace("%7E", "~")

        private fun sha256Hex(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        private fun hmacSha256(key: ByteArray, data: String): ByteArray =
            Mac.getInstance("HmacSHA256").run {
                init(SecretKeySpec(key, "HmacSHA256"))
                doFinal(data.toByteArray(Charsets.UTF_8))
            }

        private fun openSignedConn(
            method: String,
            objectKey: String,
            queryParams: List<Pair<String, String>> = emptyList(),
            payloadBytes: ByteArray = ByteArray(0),
            extraHeaders: Map<String, String> = emptyMap(),
        ): HttpURLConnection {
            val now = Date()
            val amzDate = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(now)
            val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(now)

            val trimmedKey = objectKey.trimStart('/')
            val canonicalUri = "/" + encodeUriPath(if (trimmedKey.isEmpty()) bucket else "$bucket/$trimmedKey")
            val sortedQuery = queryParams.sortedBy { it.first }
            val canonicalQuery = sortedQuery.joinToString("&") { (k, v) -> "${encodeQueryParam(k)}=${encodeQueryParam(v)}" }
            val payloadHash = sha256Hex(payloadBytes)

            val hdrs = sortedMapOf<String, String>(
                "host" to authorityHost,
                "x-amz-content-sha256" to payloadHash,
                "x-amz-date" to amzDate,
            )
            extraHeaders.forEach { (k, v) -> hdrs[k.lowercase(Locale.US)] = v.trim() }

            val canonicalHeaders = hdrs.entries.joinToString("") { "${it.key}:${it.value}\n" }
            val signedHeaders = hdrs.keys.joinToString(";")
            val canonicalRequest = "$method\n$canonicalUri\n$canonicalQuery\n$canonicalHeaders\n$signedHeaders\n$payloadHash"

            val scope = "$dateStamp/$region/s3/aws4_request"
            val stringToSign = "AWS4-HMAC-SHA256\n$amzDate\n$scope\n${sha256Hex(canonicalRequest.toByteArray(Charsets.UTF_8))}"

            val kDate = hmacSha256(("AWS4$secretKey").toByteArray(Charsets.UTF_8), dateStamp)
            val kRegion = hmacSha256(kDate, region)
            val kService = hmacSha256(kRegion, "s3")
            val kSigning = hmacSha256(kService, "aws4_request")
            val sig = hmacSha256(kSigning, stringToSign).joinToString("") { "%02x".format(it) }

            val authHeader = "AWS4-HMAC-SHA256 Credential=$accessKey/$scope, SignedHeaders=$signedHeaders, Signature=$sig"
            val fullUrl = "$scheme://$authorityHost$canonicalUri" + if (canonicalQuery.isEmpty()) "" else "?$canonicalQuery"
            val conn = URL(fullUrl).openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = 12_000
            conn.readTimeout = 30_000
            hdrs.forEach { (k, v) -> if (k != "host") conn.setRequestProperty(k, v) }
            conn.setRequestProperty("Authorization", authHeader)
            if (payloadBytes.isNotEmpty() || method == "PUT") {
                conn.doOutput = true
                conn.outputStream.use { it.write(payloadBytes) }
            }
            return conn
        }

        override fun list(remotePath: String): List<RemoteEntry> {
            val cleanPrefix = remotePath.trim('/').let { if (it.isEmpty()) "" else "$it/" }
            val params = mutableListOf("list-type" to "2", "delimiter" to "/", "max-keys" to "500")
            if (cleanPrefix.isNotEmpty()) params.add("prefix" to cleanPrefix)

            val conn = openSignedConn("GET", "", params)
            val code = conn.responseCode
            val xml = (if (code in 200..299) conn.inputStream else conn.errorStream)?.use { it.readBytes() } ?: ByteArray(0)
            if (code !in 200..299) {
                throw IllegalStateException("S3 ListObjects gagal (HTTP $code): ${String(xml, Charsets.UTF_8).take(160)}")
            }

            val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
                .newDocumentBuilder().parse(ByteArrayInputStream(xml))
            val out = mutableListOf<RemoteEntry>()

            val prefixes = doc.getElementsByTagName("CommonPrefixes")
            for (i in 0 until prefixes.length) {
                val el = prefixes.item(i) as? Element ?: continue
                val pStr = el.getElementsByTagName("Prefix").item(0)?.textContent.orEmpty()
                val dirName = pStr.removePrefix(cleanPrefix).trimEnd('/')
                if (dirName.isNotBlank()) {
                    out.add(RemoteEntry(name = dirName, path = "/$pStr", isDir = true, size = 0L, modifiedMs = 0L))
                }
            }

            val contents = doc.getElementsByTagName("Contents")
            for (i in 0 until contents.length) {
                val el = contents.item(i) as? Element ?: continue
                val key = el.getElementsByTagName("Key").item(0)?.textContent.orEmpty()
                if (key == cleanPrefix || key.isBlank()) continue
                val name = key.removePrefix(cleanPrefix)
                if (name.isBlank() || name.endsWith("/")) continue
                val sz = el.getElementsByTagName("Size").item(0)?.textContent?.toLongOrNull() ?: 0L
                out.add(RemoteEntry(name = name, path = "/$key", isDir = false, size = sz, modifiedMs = 0L))
            }
            return out.sortedWith(compareBy<RemoteEntry> { !it.isDir }.thenBy { it.name.lowercase() })
        }

        override fun download(remotePath: String, out: OutputStream, onBytes: (Long) -> Unit) {
            val conn = openSignedConn("GET", remotePath.trimStart('/'))
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("S3 GetObject gagal (HTTP $code)")
            conn.inputStream.use { inp -> copyWithProgress(inp, out, onBytes) }
        }

        override fun upload(localInput: InputStream, remotePath: String, onBytes: (Long) -> Unit) {
            val bytes = localInput.readBytes()
            val conn = openSignedConn("PUT", remotePath.trimStart('/'), payloadBytes = bytes)
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("S3 PutObject gagal (HTTP $code)")
            onBytes(bytes.size.toLong())
        }

        override fun mkdir(remotePath: String) {
            val dirKey = remotePath.trim('/').let { if (it.isEmpty()) "" else "$it/" }
            if (dirKey.isEmpty()) return
            val conn = openSignedConn("PUT", dirKey, payloadBytes = ByteArray(0))
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("S3 Mkdir gagal (HTTP $code)")
        }

        override fun delete(entry: RemoteEntry) {
            val key = entry.path.trimStart('/')
            val conn = openSignedConn("DELETE", key)
            val code = conn.responseCode
            if (code !in 200..299 && code != 204) throw IllegalStateException("S3 DeleteObject gagal (HTTP $code)")
        }

        override fun rename(entry: RemoteEntry, newName: String) {
            val oldKey = entry.path.trimStart('/')
            val parent = oldKey.substringBeforeLast('/', "")
            val newKey = if (parent.isEmpty()) newName else "$parent/$newName"
            val copySrc = "/$bucket/" + encodeUriPath(oldKey)
            val putConn = openSignedConn("PUT", newKey, extraHeaders = mapOf("x-amz-copy-source" to copySrc))
            val putCode = putConn.responseCode
            if (putCode !in 200..299) throw IllegalStateException("S3 CopyObject gagal (HTTP $putCode)")
            delete(entry)
        }

        override fun close() = Unit
    }

    private fun copyWithProgress(inp: InputStream, out: OutputStream, onBytes: (Long) -> Unit) {
        val buf = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val r = inp.read(buf)
            if (r <= 0) break
            out.write(buf, 0, r)
            total += r
            onBytes(total)
        }
        out.flush()
    }
}
