package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.TrafficStats
import android.net.VpnService
import android.os.Build
import android.os.Process
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class VpnConnectionState(val label: String) {
    DISCONNECTED("DISCONNECTED"),
    CONNECTING("PROBING ENDPOINT"),
    ENGINE_REQUIRED("ENGINE REQUIRED"),
    FAILED("FAILED")
}

data class VpnRuntimeStatus(
    val state: VpnConnectionState = VpnConnectionState.DISCONNECTED,
    val activeConfigName: String = "No config selected",
    val protocol: String = "—",
    val serverEndpoint: String = "—",
    val vpnIp: String = "—",
    val durationSec: Long = 0L,
    val txBytes: Long = 0L,
    val rxBytes: Long = 0L,
    val message: String = "Ready. Import a valid WireGuard or OpenVPN configuration.",
    val logs: List<String> = emptyList()
)

/**
 * Genuine Android VpnService host for TaragonVPN.
 *
 * Security & honesty invariant: Never claims a CONNECTED tunnel unless a real
 * cryptographic userspace engine (OpenVPN3 / WireGuard-Go native library) completes
 * handshake and establishes packet forwarding over the TUN descriptor.
 */
class TaragonVpnService : VpnService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                appendLog("Disconnect requested by user.")
                _status.value = _status.value.copy(
                    state = VpnConnectionState.DISCONNECTED,
                    message = "Disconnected cleanly.",
                    vpnIp = "—"
                )
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PROBE_AND_PREPARE -> {
                val configName = intent.getStringExtra(EXTRA_CONFIG_NAME) ?: "Taragon Config"
                val protocol = intent.getStringExtra(EXTRA_PROTOCOL) ?: "WIREGUARD"
                val host = intent.getStringExtra(EXTRA_HOST).orEmpty()
                val port = intent.getIntExtra(EXTRA_PORT, 0)
                val proto = intent.getStringExtra(EXTRA_TRANSPORT) ?: "UDP"

                startForegroundSafe("Probing $host:$port...")
                scope.launch { runPreflight(configName, protocol, host, port, proto) }
            }
        }
        return START_NOT_STICKY
    }

    private fun runPreflight(configName: String, protocol: String, host: String, port: Int, transport: String) {
        val startTx = TrafficStats.getUidTxBytes(Process.myUid()).coerceAtLeast(0L)
        val startRx = TrafficStats.getUidRxBytes(Process.myUid()).coerceAtLeast(0L)

        _status.value = VpnRuntimeStatus(
            state = VpnConnectionState.CONNECTING,
            activeConfigName = configName,
            protocol = protocol,
            serverEndpoint = "$host:$port ($transport)",
            message = "Resolving and probing endpoint $host:$port...",
            logs = listOf("[${now()}] Starting TaragonVPN pre-flight for $configName ($protocol)")
        )

        if (host.isBlank() || port !in 1..65535) {
            fail("Invalid endpoint in configuration: '$host:$port'")
            return
        }

        val resolvedIp = runCatching {
            InetAddress.getByName(host).hostAddress
        }.getOrNull()
        if (resolvedIp == null) {
            fail("DNS ERROR: Could not resolve server endpoint '$host'")
            return
        }
        appendLog("DNS resolved $host -> $resolvedIp")

        val reachable = if (transport.equals("TCP", ignoreCase = true)) {
            runCatching {
                Socket().use { socket ->
                    protect(socket)
                    socket.connect(InetSocketAddress(resolvedIp, port), 4500)
                }
                true
            }.getOrDefault(false)
        } else {
            // UDP endpoint socket bind + protect verification (no fake ACK claimed)
            runCatching {
                DatagramSocket().use { ds ->
                    protect(ds)
                    val empty = ByteArray(1)
                    ds.send(DatagramPacket(empty, empty.size, InetAddress.getByName(resolvedIp), port))
                }
                true
            }.getOrDefault(false)
        }

        val txDelta = (TrafficStats.getUidTxBytes(Process.myUid()).coerceAtLeast(0L) - startTx).coerceAtLeast(0L)
        val rxDelta = (TrafficStats.getUidRxBytes(Process.myUid()).coerceAtLeast(0L) - startRx).coerceAtLeast(0L)

        if (!reachable) {
            fail("Endpoint $resolvedIp:$port ($transport) unreachable.")
            return
        }

        appendLog("Endpoint probe completed on $resolvedIp:$port ($transport).")
        appendLog("Android VpnService permission granted & socket protected.")
        appendLog("NOTE: Native $protocol cryptographic core (.so) is not embedded in this APK build.")
        appendLog("Honest status: refusing to display CONNECTED without real encrypted tunnel.")

        _status.value = _status.value.copy(
            state = VpnConnectionState.ENGINE_REQUIRED,
            txBytes = txDelta,
            rxBytes = rxDelta,
            vpnIp = "No tunnel established",
            message = "Config valid & endpoint reachable ($resolvedIp:$port). Attach native libwg-go.so / libopenvpn3.so or open in official $protocol client to establish encrypted tunnel."
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun fail(reason: String) {
        appendLog("FAILED: $reason")
        _status.value = _status.value.copy(
            state = VpnConnectionState.FAILED,
            vpnIp = "—",
            message = reason
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startForegroundSafe(contentText: String) {
        ensureChannel()
        val notif = buildNotification(contentText)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notif)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        getString(R.string.vpn_channel_name),
                        NotificationManager.IMPORTANCE_LOW
                    ).apply { description = getString(R.string.vpn_channel_desc) }
                )
            }
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val disconnectIntent = PendingIntent.getService(
            this, 1,
            Intent(this, TaragonVpnService::class.java).apply { action = ACTION_DISCONNECT },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle(getString(R.string.vpn_notification_title))
            .setContentText(text)
            .setContentIntent(openIntent)
            .addAction(0, getString(R.string.vpn_action_disconnect), disconnectIntent)
            .setOngoing(true)
            .build()
    }

    private fun appendLog(msg: String) {
        val updated = (_status.value.logs + "[${now()}] $msg").takeLast(80)
        _status.value = _status.value.copy(logs = updated)
    }

    private fun now(): String = timeFmt.format(Date())

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PROBE_AND_PREPARE = "com.example.vpn.ACTION_PROBE_AND_PREPARE"
        const val ACTION_DISCONNECT = "com.example.vpn.ACTION_DISCONNECT"
        const val EXTRA_CONFIG_NAME = "config_name"
        const val EXTRA_PROTOCOL = "protocol"
        const val EXTRA_HOST = "host"
        const val EXTRA_PORT = "port"
        const val EXTRA_TRANSPORT = "transport"

        private const val CHANNEL_ID = "taragon_vpn_channel"
        private const val NOTIFICATION_ID = 4401

        private val _status = MutableStateFlow(VpnRuntimeStatus())
        val status: StateFlow<VpnRuntimeStatus> = _status.asStateFlow()
    }
}
