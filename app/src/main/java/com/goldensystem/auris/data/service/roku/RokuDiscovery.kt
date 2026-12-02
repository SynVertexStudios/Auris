package com.goldensystem.auris.data.service.roku

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI

/** Descobre Rokus na rede local via SSDP (`ST: roku:ecp`). */
class RokuDiscovery(
    private val context: Context,
    private val ecp: RokuEcpClient
) {
    private companion object {
        const val TAG = "RokuDiscovery"
        const val SSDP_ADDRESS = "239.255.255.250"
        const val SSDP_PORT = 1900
        val M_SEARCH = (
            "M-SEARCH * HTTP/1.1\r\n" +
                "Host: 239.255.255.250:1900\r\n" +
                "Man: \"ssdp:discover\"\r\n" +
                "ST: roku:ecp\r\n" +
                "MX: 2\r\n\r\n"
            ).toByteArray()
    }

    private data class Found(val host: String, val port: Int, val usn: String?)

    suspend fun scan(timeoutMs: Long = 2800L): List<RokuDevice> {
        val found = withContext(Dispatchers.IO) { ssdpSearch(timeoutMs) }
        if (found.isEmpty()) return emptyList()
        return coroutineScope {
            found.map { f -> async { toDevice(f) } }.awaitAll()
        }.distinctBy { it.id }
    }

    /** Fallback quando o roteador bloqueia multicast: pessoa digita o IP. */
    suspend fun probe(host: String): RokuDevice? = toDevice(Found(host.trim(), 8060, null))
        .takeIf { ecp.queryDeviceInfo(it.baseUrl) != null }

    private suspend fun toDevice(f: Found): RokuDevice {
        val base = "http://${f.host}:${f.port}"
        val info = ecp.queryDeviceInfo(base)
        val serial = info?.serial ?: f.usn?.substringAfterLast(':')
        return RokuDevice(
            id = serial ?: f.host,
            name = info?.name ?: info?.modelName ?: "Roku (${f.host})",
            host = f.host,
            port = f.port,
            modelName = info?.modelName,
            isTv = info?.isTv ?: false
        )
    }

    private fun ssdpSearch(timeoutMs: Long): List<Found> {
        val results = LinkedHashMap<String, Found>()
        val lock = runCatching {
            context.applicationContext.getSystemService(WifiManager::class.java)
                ?.createMulticastLock("auris-roku-ssdp")
                ?.apply { setReferenceCounted(false); acquire() }
        }.getOrNull()
        try {
            DatagramSocket().use { socket ->
                bindToLan(socket)
                socket.broadcast = true
                socket.soTimeout = 400
                val group = InetAddress.getByName(SSDP_ADDRESS)
                repeat(2) { socket.send(DatagramPacket(M_SEARCH, M_SEARCH.size, group, SSDP_PORT)) }

                val buf = ByteArray(2048)
                val deadline = System.currentTimeMillis() + timeoutMs
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        socket.receive(packet)
                        parseResponse(String(packet.data, 0, packet.length))?.let { results.putIfAbsent(it.host, it) }
                    } catch (_: SocketTimeoutException) {
                        // continua até o deadline
                    }
                }
            }
        } catch (t: Throwable) {
            Timber.tag(TAG).w(t, "SSDP falhou")
        } finally {
            runCatching { lock?.release() }
        }
        return results.values.toList()
    }

    private fun parseResponse(raw: String): Found? {
        val headers = raw.lineSequence()
            .mapNotNull { line ->
                val i = line.indexOf(':')
                if (i <= 0) null else line.substring(0, i).trim().lowercase() to line.substring(i + 1).trim()
            }.toMap()
        if (headers["st"]?.contains("roku:ecp", ignoreCase = true) != true) return null
        val uri = runCatching { URI(headers["location"] ?: return null) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        return Found(host, if (uri.port > 0) uri.port else 8060, headers["usn"])
    }

    @Suppress("DEPRECATION")
    private fun bindToLan(socket: DatagramSocket) {
        runCatching {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return
            val lan = cm.allNetworks.firstOrNull { network ->
                cm.getNetworkCapabilities(network)?.let {
                    it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                        it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                } == true
            }
            lan?.bindSocket(socket)
        }
    }
}
