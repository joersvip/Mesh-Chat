package com.example.core.util

import android.content.Context
import com.example.core.crypto.CryptoManager
import java.util.UUID

class UUIDManager(
    private val context: Context,
    private val cryptoManager: CryptoManager
) {

    private val sharedPrefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    /**
     * Retrieves the existing permanent Device UUID or generates a new one.
     * Always encrypted when stored on disk.
     */
    fun getOrCreateDeviceUUID(): String {
        val encryptedUuid = sharedPrefs.getString(KEY_DEVICE_UUID, null)
        if (encryptedUuid != null) {
            val decrypted = cryptoManager.decryptString(encryptedUuid)
            // Validate it's a valid UUID, otherwise regenerate
            if (isValidUUID(decrypted)) {
                return decrypted
            }
        }

        // Generate new UUID v4
        val newUuid = UUID.randomUUID().toString()
        val encrypted = cryptoManager.encryptString(newUuid)
        sharedPrefs.edit().putString(KEY_DEVICE_UUID, encrypted).apply()
        return newUuid
    }

    private fun isValidUUID(uuidString: String): Boolean {
        return try {
            UUID.fromString(uuidString)
            true
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        private const val PREFS_NAME = "mesh_comm_uuid_prefs"
        private const val KEY_DEVICE_UUID = "device_uuid"
    }
}
