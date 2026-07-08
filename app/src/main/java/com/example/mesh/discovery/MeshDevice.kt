package com.example.mesh.discovery

enum class ConnectionType {
    BLE,
    WIFI_DIRECT,
    NEARBY,
    INTERNET
}

data class MeshDevice(
    val uuid: String,
    val displayName: String,
    val avatarId: String,
    val status: String,
    val rssi: Int,
    val connectionType: ConnectionType,
    val lastSeen: Long,
    val isConnected: Boolean = false
)
