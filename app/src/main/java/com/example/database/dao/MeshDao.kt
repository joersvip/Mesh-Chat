package com.example.database.dao

import androidx.room.*
import com.example.database.entities.*
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY lastSeen DESC")
    fun getAllDevicesFlow(): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM devices WHERE uuid = :uuid")
    suspend fun getDeviceByUuid(uuid: String): DeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateDevice(device: DeviceEntity)

    @Delete
    suspend fun deleteDevice(device: DeviceEntity)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM conversations ORDER BY lastMessageTime DESC")
    fun getAllConversationsFlow(): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getConversationById(id: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateConversation(conversation: ConversationEntity)

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun getMessagesForConversationFlow(conversationId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("UPDATE messages SET status = :status WHERE id = :messageId")
    suspend fun updateMessageStatus(messageId: String, status: String)

    @Query("SELECT * FROM attachments WHERE messageId = :messageId")
    suspend fun getAttachmentsForMessage(messageId: String): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(attachment: AttachmentEntity)
}

@Dao
interface GroupDao {
    @Query("SELECT * FROM groups ORDER BY name ASC")
    fun getAllGroupsFlow(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM groups WHERE id = :groupId")
    suspend fun getGroupById(groupId: String): GroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: GroupEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: GroupMemberEntity)

    @Query("SELECT userUuid FROM group_members WHERE groupId = :groupId")
    suspend fun getMembersForGroup(groupId: String): List<String>
}

@Dao
interface NearbyDeviceDao {
    @Query("SELECT * FROM nearby_devices ORDER BY rssi DESC")
    fun getNearbyDevicesFlow(): Flow<List<NearbyDeviceEntity>>

    @Query("SELECT * FROM nearby_devices WHERE uuid = :uuid")
    suspend fun getNearbyDeviceByUuid(uuid: String): NearbyDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateNearbyDevice(device: NearbyDeviceEntity)

    @Query("DELETE FROM nearby_devices WHERE uuid = :uuid")
    suspend fun removeNearbyDevice(uuid: String)

    @Query("DELETE FROM nearby_devices")
    suspend fun clearAllNearbyDevices()

    @Query("SELECT * FROM connection_history ORDER BY timestamp DESC LIMIT 50")
    fun getConnectionHistoryFlow(): Flow<List<ConnectionHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConnectionHistory(history: ConnectionHistoryEntity)
}
