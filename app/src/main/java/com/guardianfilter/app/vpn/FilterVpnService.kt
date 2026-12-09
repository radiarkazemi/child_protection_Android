package com.guardianfilter.app.vpn

import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.R
import com.guardianfilter.app.data.AdultDomainList
import com.guardianfilter.app.ui.PinGateActivity
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Local VPN that inspects DNS queries and sinks blocked adult domains.
 * With Device Owner always-on + lockdown, third-party VPNs cannot bypass this path.
 * Without Device Owner, parents should keep this VPN connected; Accessibility URL
 * scanning remains a second line of defense.
 */
class FilterVpnService : VpnService() {
    private var tunInterface: ParcelFileDescriptor? = null
    private val running = AtomicBoolean(false)
    private var worker: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopFilter()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> startFilter()
        }
        return START_STICKY
    }

    private fun startFilter() {
        if (running.get()) return
        val prefs = GuardianApp.instance.prefs
        if (!prefs.webFilterEnabled || prefs.isTemporarilyPaused()) {
            stopSelf()
            return
        }

        val configure = Builder()
            .setSession(getString(R.string.app_name))
            .setMtu(1500)
            .addAddress("10.0.0.2", 32)
            .addDnsServer("10.0.0.1")
            .addRoute("0.0.0.0", 0)
            .setBlocking(true)

        // Do not capture our own traffic loops beyond DNS handling
        try {
            configure.addDisallowedApplication(packageName)
        } catch (_: Exception) {
        }

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, PinGateActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        configure.setConfigureIntent(openIntent)

        tunInterface = configure.establish()
        if (tunInterface == null) {
            Log.e(TAG, "Failed to establish VPN interface")
            stopSelf()
            return
        }

        startForeground(
            NOTIFICATION_ID,
            NotificationCompat.Builder(this, GuardianApp.CHANNEL_FILTER)
                .setContentTitle(getString(R.string.vpn_notification_title))
                .setContentText(getString(R.string.vpn_notification_text))
                .setSmallIcon(R.drawable.ic_shield)
                .setOngoing(true)
                .setContentIntent(openIntent)
                .build()
        )

        running.set(true)
        worker = thread(name = "guardian-vpn-dns", isDaemon = true) {
            pumpDns(tunInterface!!)
        }
    }

    private fun stopFilter() {
        running.set(false)
        worker?.interrupt()
        worker = null
        try {
            tunInterface?.close()
        } catch (_: Exception) {
        }
        tunInterface = null
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    override fun onDestroy() {
        stopFilter()
        super.onDestroy()
    }

    private fun pumpDns(tun: ParcelFileDescriptor) {
        val input = FileInputStream(tun.fileDescriptor)
        val output = FileOutputStream(tun.fileDescriptor)
        val packet = ByteArray(32767)
        val prefs = GuardianApp.instance.prefs

        while (running.get()) {
            val length = try {
                input.read(packet)
            } catch (_: Exception) {
                break
            }
            if (length <= 0) continue

            // IPv4 only for DNS filter path
            val version = (packet[0].toInt() shr 4) and 0xF
            if (version != 4) continue
            val ihl = (packet[0].toInt() and 0xF) * 4
            if (length < ihl + 8) continue
            val protocol = packet[9].toInt() and 0xFF
            if (protocol != 17) continue // UDP

            val srcPort = ((packet[ihl].toInt() and 0xFF) shl 8) or (packet[ihl + 1].toInt() and 0xFF)
            val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
            if (dstPort != 53 && srcPort != 53) continue

            val udpHeader = ihl
            val dnsOffset = udpHeader + 8
            if (length <= dnsOffset + 12) continue

            if (dstPort == 53) {
                if (!prefs.webFilterEnabled || prefs.isTemporarilyPaused()) continue
                val qname = DnsHelper.readQueryName(packet, dnsOffset) ?: continue
                val blocked = AdultDomainList.isBlockedHost(
                    qname,
                    prefs.getCustomBlockedDomains(),
                    prefs.getAllowlistDomains()
                )
                if (blocked) {
                    prefs.bumpBlockEvent("web", qname)
                    val response = DnsHelper.buildNxDomainOrSinkhole(packet, length, ihl)
                    if (response != null) {
                        try {
                            output.write(response)
                        } catch (_: Exception) {
                        }
                    }
                    continue
                }
                // Forward allowed DNS to upstream resolver
                forwardDns(packet, length, ihl, output)
            }
        }
    }

    private fun forwardDns(
        packet: ByteArray,
        length: Int,
        ihl: Int,
        output: FileOutputStream
    ) {
        val dnsOffset = ihl + 8
        val dnsLen = length - dnsOffset
        if (dnsLen <= 0) return
        val query = packet.copyOfRange(dnsOffset, length)
        try {
            DatagramSocket().use { socket ->
                protect(socket)
                socket.soTimeout = 2500
                val upstream = InetAddress.getByName("1.1.1.1")
                socket.send(DatagramPacket(query, query.size, upstream, 53))
                val buf = ByteArray(4096)
                val resp = DatagramPacket(buf, buf.size)
                socket.receive(resp)
                val ipPacket = DnsHelper.wrapUdpResponse(packet, length, ihl, buf, resp.length)
                if (ipPacket != null) {
                    output.write(ipPacket)
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "DNS forward failed: ${e.message}")
        }
    }

    companion object {
        const val ACTION_STOP = "com.guardianfilter.app.STOP_VPN"
        private const val TAG = "FilterVpnService"
        private const val NOTIFICATION_ID = 42

        fun start(context: android.content.Context) {
            val intent = Intent(context, FilterVpnService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: android.content.Context) {
            try {
                val intent = Intent(context, FilterVpnService::class.java).apply {
                    action = ACTION_STOP
                }
                context.startService(intent)
            } catch (_: Exception) {
            }
            try {
                context.stopService(Intent(context, FilterVpnService::class.java))
            } catch (_: Exception) {
            }
        }

        fun prepareIntent(context: android.content.Context): Intent? =
            prepare(context)
    }
}

object DnsHelper {
    fun readQueryName(packet: ByteArray, dnsOffset: Int): String? {
        var idx = dnsOffset + 12
        if (idx >= packet.size) return null
        val labels = mutableListOf<String>()
        while (idx < packet.size) {
            val len = packet[idx].toInt() and 0xFF
            if (len == 0) break
            if (len and 0xC0 == 0xC0) break // compression — unexpected in question
            idx++
            if (idx + len > packet.size) return null
            labels += String(packet, idx, len, Charsets.US_ASCII)
            idx += len
        }
        return labels.joinToString(".").lowercase().ifBlank { null }
    }

    fun buildNxDomainOrSinkhole(request: ByteArray, length: Int, ihl: Int): ByteArray? {
        // Swap IP src/dst, UDP ports, and return a DNS response pointing to 0.0.0.0
        val dnsOffset = ihl + 8
        if (length <= dnsOffset + 12) return null
        val out = request.copyOf(length + 16)
        // swap IPs
        for (i in 0 until 4) {
            val a = out[12 + i]
            out[12 + i] = out[16 + i]
            out[16 + i] = a
        }
        // swap ports
        val sp0 = out[ihl]
        val sp1 = out[ihl + 1]
        out[ihl] = out[ihl + 2]
        out[ihl + 1] = out[ihl + 3]
        out[ihl + 2] = sp0
        out[ihl + 3] = sp1

        // DNS flags: response + recursion + name error-ish; we synthesize A 0.0.0.0
        out[dnsOffset + 2] = 0x81.toByte()
        out[dnsOffset + 3] = 0x80.toByte()
        // Answer count = 1
        out[dnsOffset + 6] = 0
        out[dnsOffset + 7] = 1
        // Append minimal answer: pointer to name, type A, class IN, TTL, RDLENGTH, 0.0.0.0
        var p = length
        // Ensure capacity
        val answer = byteArrayOf(
            0xC0.toByte(), 0x0C,
            0x00, 0x01, // A
            0x00, 0x01, // IN
            0x00, 0x00, 0x00, 0x3C, // TTL 60
            0x00, 0x04,
            0x00, 0x00, 0x00, 0x00
        )
        val result = ByteArray(length + answer.size)
        System.arraycopy(out, 0, result, 0, length)
        System.arraycopy(answer, 0, result, length, answer.size)
        p = length + answer.size

        // Update IP total length
        val totalLen = p
        result[2] = ((totalLen shr 8) and 0xFF).toByte()
        result[3] = (totalLen and 0xFF).toByte()
        // UDP length
        val udpLen = totalLen - ihl
        result[ihl + 4] = ((udpLen shr 8) and 0xFF).toByte()
        result[ihl + 5] = (udpLen and 0xFF).toByte()
        // Clear checksums (acceptable on many stacks for local TUN)
        result[10] = 0
        result[11] = 0
        result[ihl + 6] = 0
        result[ihl + 7] = 0
        return result
    }

    fun wrapUdpResponse(
        request: ByteArray,
        reqLen: Int,
        ihl: Int,
        dnsPayload: ByteArray,
        dnsLen: Int
    ): ByteArray? {
        val udpLen = 8 + dnsLen
        val total = ihl + udpLen
        val out = ByteArray(total)
        System.arraycopy(request, 0, out, 0, ihl + 8)
        // swap IPs
        for (i in 0 until 4) {
            val a = out[12 + i]
            out[12 + i] = out[16 + i]
            out[16 + i] = a
        }
        // swap ports
        val sp0 = out[ihl]
        val sp1 = out[ihl + 1]
        out[ihl] = out[ihl + 2]
        out[ihl + 1] = out[ihl + 3]
        out[ihl + 2] = sp0
        out[ihl + 3] = sp1
        out[2] = ((total shr 8) and 0xFF).toByte()
        out[3] = (total and 0xFF).toByte()
        out[ihl + 4] = ((udpLen shr 8) and 0xFF).toByte()
        out[ihl + 5] = (udpLen and 0xFF).toByte()
        out[10] = 0
        out[11] = 0
        out[ihl + 6] = 0
        out[ihl + 7] = 0
        System.arraycopy(dnsPayload, 0, out, ihl + 8, dnsLen)
        return out
    }
}
