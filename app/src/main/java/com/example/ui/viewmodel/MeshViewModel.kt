package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.storage.DeviceProfile
import com.example.core.storage.DeviceProfileManager
import com.example.database.entities.*
import com.example.mesh.discovery.ConnectionType
import com.example.mesh.discovery.MeshDevice
import com.example.mesh.repository.MeshRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MeshViewModel @Inject constructor(
    private val repository: MeshRepository,
    private val profileManager: DeviceProfileManager
) : ViewModel() {

    // Device Profile state
    val profileState: StateFlow<DeviceProfile> = profileManager.profileState

    // Mesh Scan and Advertise status
    private val _isMeshActive = MutableStateFlow(true)
    val isMeshActive: StateFlow<Boolean> = _isMeshActive.asStateFlow()

    // Conversations lists
    val conversations: StateFlow<List<ConversationEntity>> = repository.conversationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Discovered nearby devices
    val nearbyDevices: StateFlow<List<NearbyDeviceEntity>> = repository.nearbyDevicesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Connection history
    val connectionHistory: StateFlow<List<ConnectionHistoryEntity>> = repository.connectionHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Automatically start local discovery and advertising on load
        viewModelScope.launch {
            repository.startLocalMesh()
        }
    }

    fun toggleMeshState() {
        viewModelScope.launch {
            if (_isMeshActive.value) {
                repository.stopLocalMesh()
                _isMeshActive.value = false
            } else {
                repository.startLocalMesh()
                _isMeshActive.value = true
            }
        }
    }

    fun updateProfile(displayName: String, avatarId: String, status: String) {
        profileManager.updateProfile(displayName, avatarId, status)
    }

    fun isInternetGatewayEnabled(): Boolean {
        return profileManager.isInternetGatewayEnabled()
    }

    fun setInternetGatewayEnabled(enabled: Boolean) {
        profileManager.setInternetGatewayEnabled(enabled)
        viewModelScope.launch {
            if (_isMeshActive.value) {
                repository.stopLocalMesh()
                repository.startLocalMesh()
            }
        }
    }

    fun getInternetGatewayUrl(): String {
        return profileManager.getInternetGatewayUrl()
    }

    fun setInternetGatewayUrl(url: String) {
        profileManager.setInternetGatewayUrl(url)
        viewModelScope.launch {
            if (_isMeshActive.value && isInternetGatewayEnabled()) {
                repository.stopLocalMesh()
                repository.startLocalMesh()
            }
        }
    }

    fun getMessagesForConversation(conversationId: String): Flow<List<MessageEntity>> {
        // Mark read when opening
        viewModelScope.launch {
            repository.markConversationRead(conversationId)
        }
        return repository.getMessagesForConversation(conversationId)
    }

    fun sendMessage(recipientUuid: String, isGroup: Boolean, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.sendMessage(recipientUuid, isGroup, text)
        }
    }

    fun connectToDevice(device: NearbyDeviceEntity) {
        viewModelScope.launch {
            repository.connectToPeer(
                MeshDevice(
                    uuid = device.uuid,
                    displayName = device.displayName,
                    avatarId = device.avatarId,
                    status = device.status,
                    rssi = device.rssi,
                    connectionType = ConnectionType.valueOf(device.connectionType),
                    lastSeen = device.lastSeen
                )
            )
        }
    }

    fun disconnectFromDevice(device: NearbyDeviceEntity) {
        viewModelScope.launch {
            repository.disconnectFromPeer(
                MeshDevice(
                    uuid = device.uuid,
                    displayName = device.displayName,
                    avatarId = device.avatarId,
                    status = device.status,
                    rssi = device.rssi,
                    connectionType = ConnectionType.valueOf(device.connectionType),
                    lastSeen = device.lastSeen
                )
            )
        }
    }
}
