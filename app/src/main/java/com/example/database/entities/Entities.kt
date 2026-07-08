package com.example.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey val uuid: String,
    val displayName: String,
    val avatarId: String,
    val status: String,
    val lastSeen: Long,
    val isBlocked: Boolean = false
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String, // Can be userUuid for 1-to-1, or groupId for group chat
    val title: String,
    val isGroup: Boolean,
    val lastMessageText: String = "",
    val lastMessageTime: Long = 0L,
    val unreadCount: Int = 0
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderUuid: String,
    val text: String,
    val timestamp: Long,
    val status: String, // "PENDING", "SENT", "DELIVERED", "READ"
    val isOutgoing: Boolean
)

@Entity(tableName = "attachments")
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val messageId: String,
    val fileName: String,
    val fileType: String,
    val fileSize: Long,
    val localPath: String
)

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val creatorUuid: String,
    val createdTime: Long
)

@Entity(tableName = "group_members", primaryKeys = ["groupId", "userUuid"])
data class GroupMemberEntity(
    val groupId: String,
    val userUuid: String,
    val joinedTime: Long
)

@Entity(tableName = "nearby_devices")
data class NearbyDeviceEntity(
    @PrimaryKey val uuid: String,
    val displayName: String,
    val avatarId: String,
    val status: String,
    val rssi: Int,
    val connectionType: String, // "BLE", "WIFI_DIRECT", "NEARBY"
    val lastSeen: Long,
    val isConnected: Boolean = false
)

@Entity(tableName = "connection_history")
data class ConnectionHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val deviceUuid: String,
    val timestamp: Long,
    val isSuccess: Boolean,
    val connectionType: String,
    val errorLog: String? = null
)
