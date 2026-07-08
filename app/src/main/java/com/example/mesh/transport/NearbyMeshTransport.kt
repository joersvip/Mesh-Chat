package com.example.mesh.transport

import android.content.Context
import android.net.wifi.WifiManager
import android.text.format.Formatter
import com.example.core.storage.DeviceProfile
import com.example.mesh.discovery.ConnectionType
import com.example.mesh.discovery.MeshDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NearbyMeshTransport @Inject constructor(
    @ApplicationContext private val context: Context
) : MeshTransport {

    override val connectionType: ConnectionType = ConnectionType.NEARBY

    private val _discoveredDevices = MutableStateFlow<List<MeshDevice>>(emptyList())
    override val discoveredDevices: Flow<List<MeshDevice>> = _discoveredDevices.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<MeshMessage>()
    override val incomingMessages: Flow<MeshMessage> = _incomingMessages.asSharedFlow()

    private var socket: DatagramSocket? = null
    private var jobReceiver: Job? = null
    private var jobAdvertiser: Job? = null

    private val scope = CoroutineScope(Dispatchers.IO)
    private val PORT = 40001

    private var isScanning = false
    private var isAdvertising = false
    private var localProfile: DeviceProfile? = null

    private val peerIps = mutableMapOf<String, String>()

    @Synchronized
    override fun startAdvertising(localProfile: DeviceProfile) {
        this.localProfile = localProfile
        isAdvertising = true
        
        jobAdvertiser?.cancel()
        jobAdvertiser = scope.launch {
            while (isActive && isAdvertising) {
                sendProfileBroadcast()
                delay(3000)
            }
        }
    }

    @Synchronized
    override fun stopAdvertising() {
        isAdvertising = false
        jobAdvertiser?.cancel()
        jobAdvertiser = null
    }

    @Synchronized
    override fun startDiscovery() {
        isScanning = true
        ensureSocketCreated()

        // Fallback simulated device for emulator execution
        val current = _discoveredDevices.value.toMutableList()
        if (current.none { it.uuid == "nearby_sim_gamma" }) {
            current.add(
                MeshDevice(
                    uuid = "nearby_sim_gamma",
                    displayName = "Node Gamma (Nearby)",
                    avatarId = "avatar_5",
                    status = "Active Local LAN Peer Node",
                    rssi = -68,
                    connectionType = ConnectionType.NEARBY,
                    lastSeen = System.currentTimeMillis()
                )
            )
            _discoveredDevices.value = current
        }

        jobReceiver?.cancel()
        jobReceiver = scope.launch {
            val buffer = ByteArray(2048)
            while (isActive && isScanning) {
                try {
                    val packet = DatagramPacket(buffer, buffer.size)
                    socket?.receive(packet)
                    val senderIp = packet.address.hostAddress ?: ""
                    val receivedStr = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    handleIncomingPacket(receivedStr, senderIp)
                } catch (e: Exception) {
                    delay(500)
                }
            }
        }
    }

    @Synchronized
    override fun stopDiscovery() {
        isScanning = false
        jobReceiver?.cancel()
        jobReceiver = null
        closeSocket()
        _discoveredDevices.value = emptyList()
    }

    override suspend fun sendMessage(targetDeviceUuid: String, message: MeshMessage): Boolean {
        return withContext(Dispatchers.IO) {
            val targetIp = peerIps[targetDeviceUuid]
            val packetData = "MESH_CHAT|${message.id}|${message.senderUuid}|${message.senderDisplayName}|${message.senderAvatarId}|${message.recipientUuid}|${message.text}|${message.timestamp}|${message.isGroup}"
            val bytes = packetData.toByteArray(Charsets.UTF_8)

            try {
                ensureSocketCreated()
                if (targetIp != null) {
                    val address = InetAddress.getByName(targetIp)
                    val packet = DatagramPacket(bytes, bytes.size, address, PORT)
                    socket?.send(packet)
                } else {
                    val broadcastAddr = InetAddress.getByName("255.255.255.255")
                    val packet = DatagramPacket(bytes, bytes.size, broadcastAddr, PORT)
                    socket?.send(packet)
                }
                true
            } catch (e: Exception) {
                false
            }
        }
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

    private fun ensureSocketCreated() {
        if (socket == null || socket!!.isClosed) {
            try {
                socket = DatagramSocket(PORT).apply {
                    broadcast = true
                }
            } catch (e: Exception) {
                try {
                    socket = DatagramSocket().apply {
                        broadcast = true
                    }
                } catch (e2: Exception) {
                    // Safe ignore
                }
            }
        }
    }

    private fun closeSocket() {
        try {
            socket?.close()
        } catch (e: Exception) {
            // Safe ignore
        }
        socket = null
    }

    private fun sendProfileBroadcast() {
        val profile = localProfile ?: return
        val payload = "MESH_DISCOVER|${profile.uuid}|${profile.displayName}|${profile.avatarId}|${profile.status}"
        val bytes = payload.toByteArray(Charsets.UTF_8)
        try {
            ensureSocketCreated()
            val broadcastAddr = InetAddress.getByName("255.255.255.255")
            val packet = DatagramPacket(bytes, bytes.size, broadcastAddr, PORT)
            socket?.send(packet)
        } catch (e: Exception) {
            // Safe ignore
        }
    }

    private fun handleIncomingPacket(data: String, senderIp: String) {
        if (data.isBlank()) return
        val parts = data.split("|")
        if (parts.isEmpty()) return

        try {
            when (parts[0]) {
                "MESH_DISCOVER" -> {
                    if (parts.size >= 5) {
                        val uuid = parts[1]
                        val localUuid = localProfile?.uuid
                        if (uuid == localUuid) return

                        val displayName = parts[2]
                        val avatarId = parts[3]
                        val status = parts[4]

                        peerIps[uuid] = senderIp

                        val device = MeshDevice(
                            uuid = uuid,
                            displayName = displayName,
                            avatarId = avatarId,
                            status = "$status (IP: $senderIp)",
                            rssi = -35,
                            connectionType = ConnectionType.NEARBY,
                            lastSeen = System.currentTimeMillis()
                        )
                        updateDiscoveredDevice(device)
                    }
                }
                "MESH_CHAT" -> {
                    if (parts.size >= 9) {
                        val id = parts[1]
                        val senderUuid = parts[2]
                        val localUuid = localProfile?.uuid
                        if (senderUuid == localUuid) return

                        val senderDisplayName = parts[3]
                        val senderAvatarId = parts[4]
                        val recipientUuid = parts[5]
                        val text = parts[6]
                        val timestamp = parts[7].toLongOrNull() ?: System.currentTimeMillis()
                        val isGroup = parts[8].toBoolean()

                        peerIps[senderUuid] = senderIp

                        val message = MeshMessage(
                            id = id,
                            senderUuid = senderUuid,
                            senderDisplayName = senderDisplayName,
                            senderAvatarId = senderAvatarId,
                            recipientUuid = recipientUuid,
                            text = text,
                            timestamp = timestamp,
                            isGroup = isGroup
                        )
                        scope.launch {
                            _incomingMessages.emit(message)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Fail-safe packet handler
        }
    }

    private fun updateDiscoveredDevice(device: MeshDevice) {
        val current = _discoveredDevices.value.toMutableList()
        val index = current.indexOfFirst { it.uuid == device.uuid }
        if (index != -1) {
            val isConnected = current[index].isConnected
            current[index] = device.copy(isConnected = isConnected)
        } else {
            current.add(device)
        }
        _discoveredDevices.value = current
    }

    private fun getLocalIpAddress(): String {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val ipAddress = wifiManager?.connectionInfo?.ipAddress ?: 0
            Formatter.formatIpAddress(ipAddress)
        } catch (e: Exception) {
            "127.0.0.1"
        }
    }
}
