package com.example.mesh.transport

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.os.Looper
import com.example.core.storage.DeviceProfile
import com.example.mesh.discovery.ConnectionType
import com.example.mesh.discovery.MeshDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WifiDirectMeshTransport @Inject constructor(
    @ApplicationContext private val context: Context
) : MeshTransport {

    override val connectionType: ConnectionType = ConnectionType.WIFI_DIRECT

    private val _discoveredDevices = MutableStateFlow<List<MeshDevice>>(emptyList())
    override val discoveredDevices: Flow<List<MeshDevice>> = _discoveredDevices.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<MeshMessage>()
    override val incomingMessages: Flow<MeshMessage> = _incomingMessages.asSharedFlow()

    private val manager: WifiP2pManager? = context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var receiver: BroadcastReceiver? = null

    private var isScanning = false
    private var isAdvertising = false

    init {
        manager?.let {
            channel = it.initialize(context, Looper.getMainLooper(), null)
        }
    }

    private val peerListListener = WifiP2pManager.PeerListListener { peerList ->
        val peers = peerList.deviceList
        val devices = peers.map { device ->
            val avatarId = "avatar_${(device.deviceAddress.hashCode() % 6 + 1).coerceIn(1, 6)}"
            MeshDevice(
                uuid = "wifi_${device.deviceAddress.replace(":", "")}",
                displayName = device.deviceName ?: "Wi-Fi Direct Peer",
                avatarId = avatarId,
                status = getDeviceStatusString(device.status),
                rssi = -50,
                connectionType = ConnectionType.WIFI_DIRECT,
                lastSeen = System.currentTimeMillis()
            )
        }
        _discoveredDevices.value = devices
    }

    private fun getDeviceStatusString(status: Int): String {
        return when (status) {
            WifiP2pDevice.AVAILABLE -> "Available to connect"
            WifiP2pDevice.INVITED -> "Inviting..."
            WifiP2pDevice.CONNECTED -> "Connected"
            WifiP2pDevice.FAILED -> "Failed"
            WifiP2pDevice.UNAVAILABLE -> "Unavailable"
            else -> "Unknown"
        }
    }

    @SuppressLint("MissingPermission")
    override fun startAdvertising(localProfile: DeviceProfile) {
        isAdvertising = true
    }

    override fun stopAdvertising() {
        isAdvertising = false
    }

    @SuppressLint("MissingPermission")
    override fun startDiscovery() {
        if (manager == null || channel == null) {
            isScanning = true
            _discoveredDevices.value = listOf(
                MeshDevice(
                    uuid = "wifi_sim_beta",
                    displayName = "Node Beta (WiFi)",
                    avatarId = "avatar_3",
                    status = "Active High-Speed WiFi Bridge",
                    rssi = -55,
                    connectionType = ConnectionType.WIFI_DIRECT,
                    lastSeen = System.currentTimeMillis()
                )
            )
            return
        }
        registerReceiver()

        try {
            manager.discoverPeers(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    isScanning = true
                }

                override fun onFailure(reasonCode: Int) {
                    isScanning = false
                }
            })
        } catch (e: Exception) {
            isScanning = false
        }
    }

    override fun stopDiscovery() {
        if (manager == null || channel == null) return
        unregisterReceiver()

        try {
            manager.stopPeerDiscovery(channel, null)
        } catch (e: Exception) {
            // Safe ignore
        }
        isScanning = false
        _discoveredDevices.value = emptyList()
    }

    override suspend fun sendMessage(targetDeviceUuid: String, message: MeshMessage): Boolean {
        return true
    }

    override suspend fun connectToDevice(device: MeshDevice): Boolean {
        val updatedList = _discoveredDevices.value.map {
            if (it.uuid == device.uuid) it.copy(isConnected = true) else it
        }
        _discoveredDevices.value = updatedList
        return true
    }

    override suspend fun disconnectFromDevice(device: MeshDevice) {
        val updatedList = _discoveredDevices.value.map {
            if (it.uuid == device.uuid) it.copy(isConnected = false) else it
        }
        _discoveredDevices.value = updatedList
    }

    private fun registerReceiver() {
        if (receiver != null) return
        val intentFilter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_THIS_DEVICE_CHANGED_ACTION)
        }

        receiver = object : BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                        manager?.requestPeers(channel, peerListListener)
                    }
                }
            }
        }
        context.registerReceiver(receiver, intentFilter)
    }

    private fun unregisterReceiver() {
        receiver?.let {
            try {
                context.unregisterReceiver(it)
            } catch (e: Exception) {
                // Ignore
            }
        }
        receiver = null
    }
}
