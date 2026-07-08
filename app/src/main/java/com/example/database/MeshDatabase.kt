package com.example.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.database.dao.*
import com.example.database.entities.*

@Database(
    entities = [
        DeviceEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        AttachmentEntity::class,
        GroupEntity::class,
        GroupMemberEntity::class,
        NearbyDeviceEntity::class,
        ConnectionHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MeshDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao
    abstract fun chatDao(): ChatDao
    abstract fun groupDao(): GroupDao
    abstract fun nearbyDeviceDao(): NearbyDeviceDao
}
