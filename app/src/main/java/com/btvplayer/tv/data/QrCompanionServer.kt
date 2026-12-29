package com.btvplayer.tv.data

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URLDecoder
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Tiny local Wi-Fi web server so the user can scan the TV QR code with their phone
 * and send Xtream Codes or M3U subscription links without typing with the TV remote.
 */
class QrCompanionServer(
    private val port: Int = 8787,
    private val onPlaylistReceived: (PlaylistConfig) -> Unit
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var worker: Thread? = null

    fun localUrl(): String {
        val ip = findLocalIpv4() ?: "127.0.0.1"
        return "http://$ip:$port"
    }

    fun start() {
        if (!running.compareAndSet(false, true)) return
        worker = Thread {
            runCatching {
                val ss = ServerSocket(port)
                serverSocket = ss
                while (running.get()) {
                    val socket = ss.accept()
                    runCatching {
                        socket.use { s ->
                            val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                            val requestLine = reader.readLine() ?: return@use
                            var contentLength = 0
                            var line: String?
                            while (reader.readLine().also { line = it } != null && line!!.isNotEmpty()) {
                                if (line!!.lowercase().startsWith("content-length:")) {
                                    contentLength = line!!.substringAfter(":").trim().toIntOrNull() ?: 0
                                }
                            }
                            if (requestLine.startsWith("POST")) {
                                val chars = CharArray(contentLength.coerceIn(0, 16_384))
                                if (contentLength > 0) reader.read(chars, 0, chars.size)
                                val body = String(chars)
                                val params = parseForm(body)
                                val type = if (params["mode"] == "m3u") PlaylistType.M3U_URL else PlaylistType.XTREAM
                                val cfg = PlaylistConfig(
                                    id = UUID.randomUUID().toString(),
                                    name = params["name"].orEmpty().ifBlank { "My IPTV" },
                                    type = type,
                                    serverUrl = params["server"].orEmpty(),
                                    username = params["username"].orEmpty(),
                                    password = params["password"].orEmpty(),
                                    m3uUrl = params["m3u"].orEmpty()
                                )
                                onPlaylistReceived(cfg)
                                val okHtml = successPage()
                                writeResponse(s.getOutputStream(), okHtml)
                            } else {
                                writeResponse(s.getOutputStream(), formPage())
                            }
                        }
                    }
                }
            }
        }.apply { isDaemon = true; start() }
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        worker = null
    }

    private fun parseForm(body: String): Map<String, String> =
        body.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()

    private fun writeResponse(out: java.io.OutputStream, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=UTF-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun findLocalIpv4(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress
    }.getOrNull()

    private fun formPage(): String = """
<!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>B Tv Player</title>
<style>
body{margin:0;padding:24px;font-family:-apple-system,sans-serif;background:linear-gradient(145deg,#120e28,#0e1729,#1e1124);color:#fff;min-height:100vh}
.card{max-width:440px;margin:auto;background:rgba(255,255,255,.1);backdrop-filter:blur(24px);border:1px solid rgba(255,255,255,.22);border-radius:26px;padding:22px}
h1{font-size:22px;margin:0 0 6px}p{font-size:13px;opacity:.78;margin:0 0 18px}
label{display:block;font-size:13px;margin:10px 0 4px;opacity:.9}
input,select{width:100%;box-sizing:border-box;padding:12px;border-radius:14px;border:1px solid rgba(255,255,255,.2);background:rgba(0,0,0,.3);color:#fff;font-size:15px}
button{width:100%;margin-top:18px;padding:14px;border:0;border-radius:999px;background:#fff;color:#0f172a;font-size:16px;font-weight:700}
</style></head><body><div class="card"><h1>B Tv Player</h1><p>ابعث بيانات اشتراكك مباشرة على التلفزيون</p>
<form method="POST"><label>النوع</label><select name="mode" id="mode" onchange="toggle()"><option value="xtream">Xtream Codes</option><option value="m3u">M3U URL</option></select>
<label>اسم الاشتراك</label><input name="name" placeholder="My IPTV">
<div id="xt"><label>رابط السيرفر</label><input name="server" placeholder="http://server.com:8080">
<label>اسم المستخدم</label><input name="username"><label>كلمة المرور</label><input name="password" type="password"></div>
<div id="m3uBox" style="display:none"><label>رابط M3U</label><input name="m3u" placeholder="http://.../playlist.m3u8"></div>
<button type="submit">إرسال للتلفزيون</button></form></div>
<script>function toggle(){var m=document.getElementById('mode').value;document.getElementById('xt').style.display=m==='xtream'?'block':'none';document.getElementById('m3uBox').style.display=m==='m3u'?'block':'none';}</script>
</body></html>
    """.trimIndent()

    private fun successPage(): String = """
<!DOCTYPE html><html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<style>body{margin:0;padding:40px;font-family:-apple-system,sans-serif;background:#0e101c;color:#fff;text-align:center}.card{max-width:400px;margin:auto;background:rgba(52,211,153,.15);border:1px solid rgba(52,211,153,.4);border-radius:26px;padding:28px}</style></head>
<body><div class="card"><h2>✓ تم الإرسال بنجاح</h2><p>بص على شاشة التلفزيون دلوقتي — جاري مزامنة اشتراكك في B Tv Player.</p></div></body></html>
    """.trimIndent()
}
