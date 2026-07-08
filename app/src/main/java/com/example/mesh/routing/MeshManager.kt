package com.example.mesh.routing

import com.example.core.storage.DeviceProfileManager
import com.example.mesh.discovery.MeshDevice
import com.example.mesh.transport.BleMeshTransport
import com.example.mesh.transport.InternetMeshTransport
import com.example.mesh.transport.MeshMessage
import com.example.mesh.transport.NearbyMeshTransport
import com.example.mesh.transport.WifiDirectMeshTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeshManager @Inject constructor(
    private val bleTransport: BleMeshTransport,
    private val wifiTransport: WifiDirectMeshTransport,
    private val nearbyTransport: NearbyMeshTransport,
    private val internetTransport: InternetMeshTransport,
    private val profileManager: DeviceProfileManager
) {
    private val scope = CoroutineScope(Dispatchers.Default)

    private val _isAdvertising = MutableStateFlow(false)
    val isAdvertising: StateFlow<Boolean> = _isAdvertising.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    // Aggregate discovered devices from all transport systems
    val allDiscoveredDevices: Flow<List<MeshDevice>> = combine(
        bleTransport.discoveredDevices,
        wifiTransport.discoveredDevices,
        nearbyTransport.discoveredDevices,
        internetTransport.discoveredDevices
    ) { ble, wifi, nearby, internet ->
        val mergedList = (ble + wifi + nearby + internet)
        // Group by device uuid and pick the best (strongest signal) if device is seen on multiple bands
        mergedList.groupBy { it.uuid }
            .map { (_, devices) ->
                devices.maxByOrNull { it.rssi } ?: devices.first()
            }
    }

    private val _incomingMessages = MutableSharedFlow<MeshMessage>()
    val incomingMessages: Flow<MeshMessage> = _incomingMessages.asSharedFlow()

    init {
        // Collect incoming messages from all transports and merge them
        bleTransport.incomingMessages.onEach { _incomingMessages.emit(it) }.launchIn(scope)
        wifiTransport.incomingMessages.onEach { _incomingMessages.emit(it) }.launchIn(scope)
        nearbyTransport.incomingMessages.onEach { _incomingMessages.emit(it) }.launchIn(scope)
        internetTransport.incomingMessages.onEach { _incomingMessages.emit(it) }.launchIn(scope)
    }

    fun startAdvertising() {
        val currentProfile = profileManager.getProfile()
        bleTransport.startAdvertising(currentProfile)
        wifiTransport.startAdvertising(currentProfile)
        nearbyTransport.startAdvertising(currentProfile)
        internetTransport.startAdvertising(currentProfile)
        _isAdvertising.value = true
    }

    fun stopAdvertising() {
        bleTransport.stopAdvertising()
        wifiTransport.stopAdvertising()
        nearbyTransport.stopAdvertising()
        internetTransport.stopAdvertising()
        _isAdvertising.value = false
    }

    fun startDiscovery() {
        bleTransport.startDiscovery()
        wifiTransport.startDiscovery()
        nearbyTransport.startDiscovery()
        internetTransport.startDiscovery()
        _isScanning.value = true
    }

    fun stopDiscovery() {
        bleTransport.stopDiscovery()
        wifiTransport.stopDiscovery()
        nearbyTransport.stopDiscovery()
        internetTransport.stopDiscovery()
        _isScanning.value = false
    }

    suspend fun sendMessage(device: MeshDevice, text: String, isGroup: Boolean): Boolean {
        val localProfile = profileManager.getProfile()
        val meshMsg = MeshMessage(
            id = java.util.UUID.randomUUID().toString(),
            senderUuid = localProfile.uuid,
            senderDisplayName = localProfile.displayName,
            senderAvatarId = localProfile.avatarId,
            recipientUuid = device.uuid,
            text = text,
            timestamp = System.currentTimeMillis(),
            isGroup = isGroup
        )

        // Delegate to the matching transport channel
        return when (device.connectionType) {
            com.example.mesh.discovery.ConnectionType.BLE -> bleTransport.sendMessage(device.uuid, meshMsg)
            com.example.mesh.discovery.ConnectionType.WIFI_DIRECT -> wifiTransport.sendMessage(device.uuid, meshMsg)
            com.example.mesh.discovery.ConnectionType.NEARBY -> nearbyTransport.sendMessage(device.uuid, meshMsg)
            com.example.mesh.discovery.ConnectionType.INTERNET -> internetTransport.sendMessage(device.uuid, meshMsg)
        }
    }

    fun connectToDevice(device: MeshDevice) {
        scope.launch {
            when (device.connectionType) {
                com.example.mesh.discovery.ConnectionType.BLE -> bleTransport.connectToDevice(device)
                com.example.mesh.discovery.ConnectionType.WIFI_DIRECT -> wifiTransport.connectToDevice(device)
                com.example.mesh.discovery.ConnectionType.NEARBY -> nearbyTransport.connectToDevice(device)
                com.example.mesh.discovery.ConnectionType.INTERNET -> internetTransport.connectToDevice(device)
            }
        }
    }

    fun disconnectFromDevice(device: MeshDevice) {
        scope.launch {
            when (device.connectionType) {
                com.example.mesh.discovery.ConnectionType.BLE -> bleTransport.disconnectFromDevice(device)
                com.example.mesh.discovery.ConnectionType.WIFI_DIRECT -> wifiTransport.disconnectFromDevice(device)
                com.example.mesh.discovery.ConnectionType.NEARBY -> nearbyTransport.disconnectFromDevice(device)
                com.example.mesh.discovery.ConnectionType.INTERNET -> internetTransport.disconnectFromDevice(device)
            }
        }
    }
}
