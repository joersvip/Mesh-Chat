package com.example.core.storage

import android.content.Context
import com.example.core.util.UUIDManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DeviceProfile(
    val uuid: String,
    val displayName: String,
    val avatarId: String,
    val status: String,
    val createdTime: Long,
    val lastSeen: Long
)

class DeviceProfileManager(
    private val context: Context,
    private val uuidManager: UUIDManager
) {

    private val sharedPrefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private val _profileState = MutableStateFlow(getProfile())
    val profileState: StateFlow<DeviceProfile> = _profileState.asStateFlow()

    fun getProfile(): DeviceProfile {
        val uuid = uuidManager.getOrCreateDeviceUUID()
        val displayName = sharedPrefs.getString(KEY_DISPLAY_NAME, "Mesh Peer_${uuid.take(4)}") ?: "Mesh Peer_${uuid.take(4)}"
        val avatarId = sharedPrefs.getString(KEY_AVATAR_ID, "avatar_1") ?: "avatar_1"
        val status = sharedPrefs.getString(KEY_STATUS, "Active on Mesh Network") ?: "Active on Mesh Network"
        val createdTime = sharedPrefs.getLong(KEY_CREATED_TIME, 0L).let {
            if (it == 0L) {
                val now = System.currentTimeMillis()
                sharedPrefs.edit().putLong(KEY_CREATED_TIME, now).apply()
                now
            } else it
        }
        val lastSeen = System.currentTimeMillis()

        return DeviceProfile(
            uuid = uuid,
            displayName = displayName,
            avatarId = avatarId,
            status = status,
            createdTime = createdTime,
            lastSeen = lastSeen
        )
    }

    fun updateProfile(displayName: String, avatarId: String, status: String) {
        sharedPrefs.edit()
            .putString(KEY_DISPLAY_NAME, displayName.trim())
            .putString(KEY_AVATAR_ID, avatarId)
            .putString(KEY_STATUS, status.trim())
            .apply()
        _profileState.value = getProfile()
    }

    fun isInternetGatewayEnabled(): Boolean {
        return sharedPrefs.getBoolean(KEY_INTERNET_ENABLED, false)
    }

    fun setInternetGatewayEnabled(enabled: Boolean) {
        sharedPrefs.edit().putBoolean(KEY_INTERNET_ENABLED, enabled).apply()
    }

    fun getInternetGatewayUrl(): String {
        return sharedPrefs.getString(KEY_INTERNET_URL, "ws://10.0.2.2:8080") ?: "ws://10.0.2.2:8080"
    }

    fun setInternetGatewayUrl(url: String) {
        sharedPrefs.edit().putString(KEY_INTERNET_URL, url.trim()).apply()
    }

    companion object {
        private const val PREFS_NAME = "mesh_comm_profile_prefs"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_AVATAR_ID = "avatar_id"
        private const val KEY_STATUS = "status"
        private const val KEY_CREATED_TIME = "created_time"
        private const val KEY_INTERNET_ENABLED = "internet_enabled"
        private const val KEY_INTERNET_URL = "internet_url"
    }
}
