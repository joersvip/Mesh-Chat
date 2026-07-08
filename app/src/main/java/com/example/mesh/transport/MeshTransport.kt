package com.example.mesh.transport

import com.example.core.storage.DeviceProfile
import com.example.mesh.discovery.ConnectionType
import com.example.mesh.discovery.MeshDevice
import kotlinx.coroutines.flow.Flow

data class MeshMessage(
    val id: String,
    val senderUuid: String,
    val senderDisplayName: String,
    val senderAvatarId: String,
    val recipientUuid: String, // Individual device UUID or Group ID
    val text: String,
    val timestamp: Long,
    val isGroup: Boolean,
    val attachmentPath: String? = null
)

interface MeshTransport {
    val connectionType: ConnectionType
    
    val discoveredDevices: Flow<List<MeshDevice>>
    val incomingMessages: Flow<MeshMessage>

    fun startAdvertising(localProfile: DeviceProfile)
    fun stopAdvertising()

    fun startDiscovery()
    fun stopDiscovery()

    suspend fun sendMessage(targetDeviceUuid: String, message: MeshMessage): Boolean
    suspend fun connectToDevice(device: MeshDevice): Boolean
    suspend fun disconnectFromDevice(device: MeshDevice)
}
