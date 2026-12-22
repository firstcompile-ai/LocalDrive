package com.localdrive.app.data.server

import android.content.Context
import com.localdrive.app.data.model.FileTypeDetector
import com.localdrive.app.data.model.ServerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

class LocalHttpServer(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    @Volatile private var running = false
    @Volatile private var rootDir: File? = null
    @Volatile private var wifiMode = false

    private val _state = MutableStateFlow(ServerState())
    val state: StateFlow<ServerState> = _state

    fun startLocalhost(dir: File, preferredPort: Int = 8080): ServerState {
        return startInternal(dir, wifi = false, preferredPort = preferredPort)
    }

    fun startWifiTransfer(dir: File, preferredPort: Int = 8088): ServerState {
        return startInternal(dir, wifi = true, preferredPort = preferredPort)
    }

    private fun startInternal(dir: File, wifi: Boolean, preferredPort: Int): ServerState {
        stop()
        rootDir = dir
        wifiMode = wifi
        val bindAddr = if (wifi) InetAddress.getByName("0.0.0.0") else InetAddress.getByName("127.0.0.1")
        var boundPort = preferredPort
        var socket: ServerSocket? = null
        for (p in preferredPort..(preferredPort + 20)) {
            try {
                socket = ServerSocket(p, 50, bindAddr)
                boundPort = p
                break
            } catch (_: Exception) {
                // try next port
            }
        }
        val activeSocket = socket ?: return ServerState()
        serverSocket = activeSocket
        running = true

        val displayHost = if (wifi) getLocalIpAddress() else "127.0.0.1"
        val newState = ServerState(
            isRunning = true,
            host = displayHost,
            port = boundPort,
            rootPath = dir.absolutePath,
            modeLabel = if (wifi) "Wi-Fi Transfer" else "Localhost Preview",
            isWifiMode = wifi
        )
        _state.value = newState

        scope.launch {
            while (running) {
                try {
                    val client = activeSocket.accept()
                    launch { handleClient(client) }
                } catch (_: Exception) {
                    if (!running) break
                }
            }
        }
        return newState
    }

    fun stop() {
        running = false
        try { serverSocket?.close() } catch (_: Exception) {}
        serverSocket = null
        _state.value = ServerState()
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.UTF_8))
            val out = BufferedOutputStream(s.getOutputStream())
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val rawPath = parts[1].substringBefore('?')
            val decodedPath = try {
                URLDecoder.decode(rawPath, "UTF-8")
            } catch (_: Exception) { rawPath }

            // Drain headers
            var line = reader.readLine()
            while (!line.isNullOrEmpty()) {
                line = reader.readLine()
            }

            val base = rootDir ?: return sendText(out, 500, "Server root not configured")
            val rel = decodedPath.removePrefix("/")
            val target = if (rel.isEmpty()) base else File(base, rel)

            // Path traversal guard
            val canonicalBase = base.canonicalPath
            val canonicalTarget = target.canonicalPath
            if (!canonicalTarget.startsWith(canonicalBase)) {
                return sendText(out, 403, "Forbidden")
            }

            if (target.isDirectory) {
                val index = File(target, "index.html")
                if (!wifiMode && index.exists() && index.isFile) {
                    return sendFile(out, index)
                }
                return sendDirectoryHtml(out, target, base)
            }

            if (target.exists() && target.isFile) {
                return sendFile(out, target)
            }
            sendText(out, 404, "Not found: $decodedPath")
        }
    }

    private fun sendFile(out: BufferedOutputStream, file: File) {
        val mime = FileTypeDetector.mimeFor(file.name)
        val headers = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: $mime\r\n")
            append("Content-Length: ${file.length()}\r\n")
            append("Cache-Control: no-store\r\n")
            if (wifiMode) {
                append("Content-Disposition: inline; filename=\"${file.name.replace("\"", "")}\"\r\n")
            }
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.UTF_8))
        FileInputStream(file).use { fis -> fis.copyTo(out, 16 * 1024) }
        out.flush()
    }

    private fun sendText(out: BufferedOutputStream, code: Int, message: String) {
        val body = message.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $code Status\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.UTF_8))
        out.write(body)
        out.flush()
    }

    private fun sendDirectoryHtml(out: BufferedOutputStream, dir: File, base: File) {
        val items = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })).orEmpty()
        val relTitle = dir.relativeTo(base).path.ifEmpty { "/" }
        val rows = items.joinToString("\n") { f ->
            val relHref = f.relativeTo(base).path.replace(File.separatorChar, '/')
            val badge = if (f.isDirectory) "FOLDER" else f.extension.uppercase().ifEmpty { "FILE" }
            val sizeText = if (f.isDirectory) "—" else formatBytes(f.length())
            "<li><a href='/$relHref'><strong>${escapeHtml(f.name)}</strong><span>$badge · $sizeText</span></a></li>"
        }
        val html = """
            <!doctype html>
            <html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>
            <title>LocalDrive - $relTitle</title>
            <style>
            body{font-family:system-ui,sans-serif;background:#f8f9fa;color:#1f2937;margin:0;padding:24px;}
            .card{max-width:760px;margin:0 auto;background:#fff;border-radius:16px;padding:20px;box-shadow:0 2px 12px rgba(0,0,0,.06);}
            h1{font-size:20px;margin:0 0 6px;color:#1a73e8;} p{color:#6b7280;margin:0 0 18px;font-size:13px;}
            ul{list-style:none;padding:0;margin:0;} li{border-top:1px solid #eef0f3;}
            a{display:flex;justify-content:space-between;align-items:center;padding:12px 6px;text-decoration:none;color:inherit;}
            a:hover{background:#f1f5f9;border-radius:8px;} span{font-size:12px;color:#64748b;}
            </style></head><body><div class='card'><h1>LocalDrive</h1><p>Offline Server · $relTitle</p><ul>$rows</ul></div></body></html>
        """.trimIndent().toByteArray(Charsets.UTF_8)

        val header = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${html.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.UTF_8))
        out.write(html)
        out.flush()
    }

    private fun escapeHtml(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        return if (mb < 1024) "%.1f MB".format(mb) else "%.2f GB".format(mb / 1024.0)
    }

    private fun getLocalIpAddress(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
        } catch (_: Exception) {}
        return "127.0.0.1"
    }
}
