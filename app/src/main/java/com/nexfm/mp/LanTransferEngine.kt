package com.nexfm.mp

import android.content.Context
import android.os.Build
import com.nexfm.SafBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import kotlin.random.Random

data class LanPeer(
    val id: String,
    val deviceName: String,
    val ip: String,
    val tcpPort: Int,
    val lastSeenMs: Long,
)

data class LanTransferStatus(
    val listening: Boolean = false,
    val localIp: String = "0.0.0.0",
    val tcpPort: Int = 45679,
    val pairingPin: String = "0000",
    val peers: List<LanPeer> = emptyList(),
    val lastEvent: String = "",
    val progress: Float = 0f,
    val transferring: Boolean = false,
)

object LanTransferEngine {
    private const val UDP_PORT = 45678
    private const val TCP_PORT = 45679
    private const val MAGIC = "GZLAN1"

    private val instanceId = UUID.randomUUID().toString().take(8)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(LanTransferStatus(pairingPin = generatePin()))
    val state: StateFlow<LanTransferStatus> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var jobs: MutableList<Job> = mutableListOf()

    private fun generatePin(): String = Random.nextInt(1000, 9999).toString()

    fun getLocalWifiIp(): String {
        runCatching {
            val ifaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            for (iface in ifaces) {
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress ?: continue
                    }
                }
            }
        }
        return "127.0.0.1"
    }

    fun startDiscoveryAndReceiver(
        context: Context,
        saveDirProvider: () -> File,
        onReceivedFiles: (List<File>) -> Unit = {},
    ) {
        if (_state.value.listening) return
        val ip = getLocalWifiIp()
        val pin = generatePin()
        _state.value = _state.value.copy(
            listening = true,
            localIp = ip,
            tcpPort = TCP_PORT,
            pairingPin = pin,
            lastEvent = "Siap menerima file di $ip:$TCP_PORT (PIN: $pin)",
        )

        // 1. UDP Broadcast Beacon + Listener
        jobs += scope.launch {
            runCatching {
                val sock = DatagramSocket(UDP_PORT).apply {
                    broadcast = true
                    reuseAddress = true
                }
                udpSocket = sock
                // Listener
                launch {
                    val buf = ByteArray(1024)
                    while (isActive && _state.value.listening) {
                        val pkt = DatagramPacket(buf, buf.size)
                        try {
                            sock.receive(pkt)
                        } catch (_: Throwable) {
                            break
                        }
                        val raw = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        runCatching {
                            val obj = JSONObject(raw)
                            val pid = obj.optString("id")
                            if (pid.isNotEmpty() && pid != instanceId) {
                                val peer = LanPeer(
                                    id = pid,
                                    deviceName = obj.optString("name", pkt.address.hostAddress ?: "Peer"),
                                    ip = pkt.address.hostAddress ?: obj.optString("ip"),
                                    tcpPort = obj.optInt("port", TCP_PORT),
                                    lastSeenMs = System.currentTimeMillis(),
                                )
                                val now = System.currentTimeMillis()
                                val updated = (_state.value.peers.filter { it.id != pid && (now - it.lastSeenMs) < 12_000L } + peer)
                                _state.value = _state.value.copy(peers = updated)
                            }
                        }
                    }
                }
                // Broadcaster
                while (isActive && _state.value.listening) {
                    val payload = JSONObject().apply {
                        put("id", instanceId)
                        put("name", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
                        put("ip", getLocalWifiIp())
                        put("port", TCP_PORT)
                    }.toString().toByteArray(Charsets.UTF_8)
                    val bcast = InetAddress.getByName("255.255.255.255")
                    runCatching { sock.send(DatagramPacket(payload, payload.size, bcast, UDP_PORT)) }
                    delay(2000L)
                }
            }
        }

        // 2. TCP Receiver Server
        val saf = SafBridge(context.applicationContext)
        jobs += scope.launch {
            runCatching {
                val ss = ServerSocket(TCP_PORT)
                serverSocket = ss
                while (isActive && _state.value.listening) {
                    val client = runCatching { ss.accept() }.getOrNull() ?: break
                    launch {
                        handleIncomingClient(client, saf, saveDirProvider(), onReceivedFiles)
                    }
                }
            }.onFailure { err ->
                _state.value = _state.value.copy(lastEvent = "Receiver berhenti: ${err.message}")
            }
        }
    }

    fun stopAll() {
        _state.value = _state.value.copy(listening = false)
        jobs.forEach { it.cancel() }
        jobs.clear()
        runCatching { udpSocket?.close() }
        runCatching { serverSocket?.close() }
        udpSocket = null
        serverSocket = null
    }

    private fun handleIncomingClient(
        socket: Socket,
        saf: SafBridge,
        destDir: File,
        onReceivedFiles: (List<File>) -> Unit,
    ) {
        socket.use { sock ->
            val dis = DataInputStream(sock.getInputStream())
            val dos = DataOutputStream(sock.getOutputStream())
            val magic = ByteArray(MAGIC.length)
            dis.readFully(magic)
            if (String(magic, Charsets.US_ASCII) != MAGIC) {
                dos.writeUTF("ERR:Protokol tidak dikenal")
                return
            }
            val metaJson = dis.readUTF()
            val meta = JSONObject(metaJson)
            val sentPin = meta.optString("pin")
            if (sentPin != _state.value.pairingPin) {
                dos.writeUTF("ERR:PIN salah")
                _state.value = _state.value.copy(lastEvent = "Koneksi ditolak: PIN salah dari ${sock.inetAddress.hostAddress}")
                return
            }
            dos.writeUTF("OK")
            dos.flush()

            val fileCount = meta.optInt("count", 0)
            val received = mutableListOf<File>()
            val buf = ByteArray(65536)
            _state.value = _state.value.copy(transferring = true, progress = 0f, lastEvent = "Menerima $fileCount berkas…")

            for (i in 0 until fileCount) {
                val rawName = dis.readUTF().substringAfterLast('/').substringAfterLast('\\')
                val size = dis.readLong().coerceAtLeast(0L)
                val safeName = rawName.ifBlank { "lan_file_${System.currentTimeMillis()}" }
                var outFile = File(destDir, safeName)
                if (outFile.exists()) {
                    outFile = File(destDir, "${outFile.nameWithoutExtension}_lan_${System.currentTimeMillis() % 10000}.${outFile.extension}")
                }
                saf.openOutput(outFile).use { out ->
                    var rem = size
                    while (rem > 0L) {
                        val toRead = minOf(buf.size.toLong(), rem).toInt()
                        val r = dis.read(buf, 0, toRead)
                        if (r <= 0) break
                        out.write(buf, 0, r)
                        rem -= r
                    }
                }
                received.add(outFile)
                _state.value = _state.value.copy(
                    progress = (i + 1).toFloat() / fileCount.coerceAtLeast(1),
                    lastEvent = "Diterima: ${outFile.name} (${i + 1}/$fileCount)",
                )
            }
            _state.value = _state.value.copy(
                transferring = false,
                progress = 1f,
                lastEvent = "Selesai menerima ${received.size} berkas di ${destDir.name}",
            )
            onReceivedFiles(received)
        }
    }

    suspend fun sendFilesToPeer(
        context: Context,
        saf: SafBridge,
        host: String,
        port: Int,
        pin: String,
        files: List<File>,
        onProgress: (Float, String) -> Unit = { _, _ -> },
    ) = withContext(Dispatchers.IO) {
        val sendable = files.filter { it.isFile }
        if (sendable.isEmpty()) throw IllegalArgumentException("Pilih minimal 1 berkas (bukan folder) untuk dikirim")
        onProgress(0.05f, "Menghubungkan ke $host:$port…")

        Socket(host.trim(), port).use { sock ->
            sock.soTimeout = 30_000
            val dos = DataOutputStream(sock.getOutputStream())
            val dis = DataInputStream(sock.getInputStream())

            dos.write(MAGIC.toByteArray(Charsets.US_ASCII))
            val meta = JSONObject().apply {
                put("pin", pin.trim())
                put("count", sendable.size)
                put("sender", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
            }
            dos.writeUTF(meta.toString())
            dos.flush()

            val reply = dis.readUTF()
            if (reply != "OK") {
                throw IllegalStateException(reply.removePrefix("ERR:"))
            }

            val totalBytes = sendable.sumOf { it.length() }.coerceAtLeast(1L)
            var sentBytes = 0L
            val buf = ByteArray(65536)

            sendable.forEachIndexed { idx, f ->
                currentCoroutineContext().ensureActive()
                dos.writeUTF(f.name)
                dos.writeLong(f.length())
                saf.openInput(f).use { inp ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val r = inp.read(buf)
                        if (r <= 0) break
                        dos.write(buf, 0, r)
                        sentBytes += r
                        val p = (sentBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                        onProgress(p, "Mengirim ${f.name} (${idx + 1}/${sendable.size})…")
                    }
                }
            }
            dos.flush()
            onProgress(1f, "Terkirim ${sendable.size} berkas ke $host")
        }
    }
}
