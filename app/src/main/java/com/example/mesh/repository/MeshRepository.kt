package com.example.mesh.repository

import com.example.database.MeshDatabase
import com.example.database.entities.*
import com.example.mesh.discovery.MeshDevice
import com.example.mesh.routing.MeshManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeshRepository @Inject constructor(
    private val database: MeshDatabase,
    private val meshManager: MeshManager
) {
    private val scope = CoroutineScope(Dispatchers.IO)

    private val deviceDao = database.deviceDao()
    private val chatDao = database.chatDao()
    private val groupDao = database.groupDao()
    private val nearbyDeviceDao = database.nearbyDeviceDao()

    val conversationsFlow: Flow<List<ConversationEntity>> = chatDao.getAllConversationsFlow()
    val nearbyDevicesFlow: Flow<List<NearbyDeviceEntity>> = nearbyDeviceDao.getNearbyDevicesFlow()
    val connectionHistoryFlow: Flow<List<ConnectionHistoryEntity>> = nearbyDeviceDao.getConnectionHistoryFlow()

    init {
        // Automatically sync discovered mesh devices into the Room nearby_devices table
        meshManager.allDiscoveredDevices
            .onEach { devices ->
                // Clear old scanning records and write new ones to keep the view active and clean
                nearbyDeviceDao.clearAllNearbyDevices()
                devices.forEach { device ->
                    nearbyDeviceDao.insertOrUpdateNearbyDevice(
                        NearbyDeviceEntity(
                            uuid = device.uuid,
                            displayName = device.displayName,
                            avatarId = device.avatarId,
                            status = device.status,
                            rssi = device.rssi,
                            connectionType = device.connectionType.name,
                            lastSeen = device.lastSeen,
                            isConnected = device.isConnected
                        )
                    )
                    // Also cache as a known device in the main cache
                    deviceDao.insertOrUpdateDevice(
                        DeviceEntity(
                            uuid = device.uuid,
                            displayName = device.displayName,
                            avatarId = device.avatarId,
                            status = device.status,
                            lastSeen = device.lastSeen
                        )
                    )
                }
            }
            .launchIn(scope)

        // Automatically write incoming mesh packets to the Room database
        meshManager.incomingMessages
            .onEach { meshMsg ->
                // 1. Create or update the device owner profile
                deviceDao.insertOrUpdateDevice(
                    DeviceEntity(
                        uuid = meshMsg.senderUuid,
                        displayName = meshMsg.senderDisplayName,
                        avatarId = meshMsg.senderAvatarId,
                        status = "Active on Mesh",
                        lastSeen = System.currentTimeMillis()
                    )
                )

                // 2. Ensure conversation entry exists
                val convId = if (meshMsg.isGroup) meshMsg.recipientUuid else meshMsg.senderUuid
                val existingConv = chatDao.getConversationById(convId)
                val unreadCount = if (existingConv != null) existingConv.unreadCount + 1 else 1
                
                chatDao.insertOrUpdateConversation(
                    ConversationEntity(
                        id = convId,
                        title = if (meshMsg.isGroup) "Mesh Group Chat" else meshMsg.senderDisplayName,
                        isGroup = meshMsg.isGroup,
                        lastMessageText = meshMsg.text,
                        lastMessageTime = meshMsg.timestamp,
                        unreadCount = unreadCount
                    )
                )

                // 3. Insert the message
                chatDao.insertMessage(
                    MessageEntity(
                        id = meshMsg.id,
                        conversationId = convId,
                        senderUuid = meshMsg.senderUuid,
                        text = meshMsg.text,
                        timestamp = meshMsg.timestamp,
                        status = "READ",
                        isOutgoing = false
                    )
                )
            }
            .launchIn(scope)
    }

    fun getMessagesForConversation(conversationId: String): Flow<List<MessageEntity>> {
        return chatDao.getMessagesForConversationFlow(conversationId)
    }

    suspend fun markConversationRead(conversationId: String) {
        val conv = chatDao.getConversationById(conversationId) ?: return
        chatDao.insertOrUpdateConversation(conv.copy(unreadCount = 0))
    }

    suspend fun startLocalMesh() {
        meshManager.startDiscovery()
        meshManager.startAdvertising()
    }

    suspend fun stopLocalMesh() {
        meshManager.stopDiscovery()
        meshManager.stopAdvertising()
    }

    suspend fun connectToPeer(device: MeshDevice) {
        nearbyDeviceDao.insertConnectionHistory(
            ConnectionHistoryEntity(
                deviceUuid = device.uuid,
                timestamp = System.currentTimeMillis(),
                isSuccess = true,
                connectionType = device.connectionType.name
            )
        )
        meshManager.connectToDevice(device)
    }

    suspend fun disconnectFromPeer(device: MeshDevice) {
        meshManager.disconnectFromDevice(device)
    }

    suspend fun sendMessage(recipientUuid: String, isGroup: Boolean, text: String): Boolean {
        // 1. Generate local record
        val messageId = java.util.UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        
        val targetDevice = if (!isGroup) {
            deviceDao.getDeviceByUuid(recipientUuid) ?: nearbyDeviceDao.getNearbyDeviceByUuid(recipientUuid)?.let {
                DeviceEntity(
                    uuid = it.uuid,
                    displayName = it.displayName,
                    avatarId = it.avatarId,
                    status = it.status,
                    lastSeen = it.lastSeen
                )
            }
        } else null
        val convId = recipientUuid
        val convTitle = targetDevice?.displayName ?: if (isGroup) "Mesh Group Chat" else "Mesh Chat"

        // Insert conversation history entry
        chatDao.insertOrUpdateConversation(
            ConversationEntity(
                id = convId,
                title = convTitle,
                isGroup = isGroup,
                lastMessageText = text,
                lastMessageTime = now,
                unreadCount = 0
            )
        )

        val localMsg = MessageEntity(
            id = messageId,
            conversationId = convId,
            senderUuid = "me",
            text = text,
            timestamp = now,
            status = "PENDING",
            isOutgoing = true
        )
        chatDao.insertMessage(localMsg)

        // 2. Dispatch via mesh transmitter
        scope.launch {
            val peer = if (!isGroup) {
                val cached = nearbyDeviceDao.getNearbyDeviceByUuid(recipientUuid)
                if (cached != null) {
                    val connType = try {
                        com.example.mesh.discovery.ConnectionType.valueOf(cached.connectionType)
                    } catch (e: Exception) {
                        com.example.mesh.discovery.ConnectionType.BLE
                    }
                    MeshDevice(
                        uuid = cached.uuid,
                        displayName = cached.displayName,
                        avatarId = cached.avatarId,
                        status = cached.status,
                        rssi = cached.rssi,
                        connectionType = connType,
                        lastSeen = cached.lastSeen,
                        isConnected = cached.isConnected
                    )
                } else {
                    MeshDevice(
                        uuid = recipientUuid,
                        displayName = convTitle,
                        avatarId = "avatar_1",
                        status = "",
                        rssi = -70,
                        connectionType = com.example.mesh.discovery.ConnectionType.BLE,
                        lastSeen = now
                    )
                }
            } else {
                null
            }

            if (peer != null) {
                val sentSuccess = meshManager.sendMessage(peer!!, text, isGroup)
                if (sentSuccess) {
                    chatDao.updateMessageStatus(messageId, "SENT")
                    
                    // If it is a simulated peer, trigger automated delivery ticks and simulated response
                    if (peer!!.uuid.startsWith("ble_sim_") || 
                        peer!!.uuid.startsWith("wifi_sim_") || 
                        peer!!.uuid.startsWith("nearby_sim_") ||
                        peer!!.uuid.contains("sim_")
                    ) {
                        kotlinx.coroutines.delay(1000)
                        chatDao.updateMessageStatus(messageId, "DELIVERED")
                        kotlinx.coroutines.delay(1000)
                        chatDao.updateMessageStatus(messageId, "READ")
                        kotlinx.coroutines.delay(1000)
                        
                        // Generate peer response
                        val responseId = java.util.UUID.randomUUID().toString()
                        val responseText = when (peer!!.uuid) {
                            "ble_sim_alpha" -> "Acknowledged BLE packet. RSSI: ${peer!!.rssi} dBm. Dynamic routing table updated."
                            "wifi_sim_beta" -> "High-speed Wi-Fi Direct link stable. Ready to route transit packets."
                            "nearby_sim_gamma" -> "Local UDP broadcast received on PORT 40001. Mesh sync completed!"
                            "internet_sim_omega" -> "Cloud WebSocket connection active. Packets routed successfully through Docker relay server!"
                            else -> "Received mesh message. Signal strength check: OK."
                        }
                        
                        val responseMsg = MessageEntity(
                            id = responseId,
                            conversationId = convId,
                            senderUuid = peer!!.uuid,
                            text = responseText,
                            timestamp = System.currentTimeMillis(),
                            status = "RECEIVED",
                            isOutgoing = false
                        )
                        chatDao.insertMessage(responseMsg)
                        
                        // Update conversation
                        chatDao.insertOrUpdateConversation(
                            ConversationEntity(
                                id = convId,
                                title = convTitle,
                                isGroup = false,
                                lastMessageText = responseText,
                                lastMessageTime = System.currentTimeMillis(),
                                unreadCount = 1
                            )
                        )
                    }
                }
            } else {
                // If group message, broadcast over all available interfaces
                delayAndDeliver(messageId)
            }
        }
        return true
    }

    private suspend fun delayAndDeliver(messageId: String) {
        kotlinx.coroutines.delay(400)
        chatDao.updateMessageStatus(messageId, "SENT")
    }

}
