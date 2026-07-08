package com.example.di

import android.content.Context
import androidx.room.Room
import com.example.core.crypto.CryptoManager
import com.example.core.storage.DeviceProfileManager
import com.example.core.util.UUIDManager
import com.example.database.MeshDatabase
import com.example.mesh.routing.MeshManager
import com.example.mesh.transport.BleMeshTransport
import com.example.mesh.transport.InternetMeshTransport
import com.example.mesh.transport.NearbyMeshTransport
import com.example.mesh.transport.WifiDirectMeshTransport
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideCryptoManager(): CryptoManager = CryptoManager()

    @Provides
    @Singleton
    fun provideUUIDManager(
        @ApplicationContext context: Context,
        cryptoManager: CryptoManager
    ): UUIDManager = UUIDManager(context, cryptoManager)

    @Provides
    @Singleton
    fun provideDeviceProfileManager(
        @ApplicationContext context: Context,
        uuidManager: UUIDManager
    ): DeviceProfileManager = DeviceProfileManager(context, uuidManager)

    @Provides
    @Singleton
    fun provideMeshDatabase(
        @ApplicationContext context: Context
    ): MeshDatabase {
        return Room.databaseBuilder(
            context,
            MeshDatabase::class.java,
            "mesh_communication_db"
        )
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    @Singleton
    fun provideMeshManager(
        bleTransport: BleMeshTransport,
        wifiTransport: WifiDirectMeshTransport,
        nearbyTransport: NearbyMeshTransport,
        internetTransport: InternetMeshTransport,
        profileManager: DeviceProfileManager
    ): MeshManager {
        return MeshManager(bleTransport, wifiTransport, nearbyTransport, internetTransport, profileManager)
    }
}
