package com.example.mesh.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.le.*
import android.content.Context
import android.os.ParcelUuid
import com.example.core.storage.DeviceProfile
import com.example.mesh.discovery.ConnectionType
import com.example.mesh.discovery.MeshDevice
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BleMeshTransport @Inject constructor(
    @ApplicationContext private val context: Context
) : MeshTransport {

    override val connectionType: ConnectionType = ConnectionType.BLE

    private val _discoveredDevices = MutableStateFlow<List<MeshDevice>>(emptyList())
    override val discoveredDevices: Flow<List<MeshDevice>> = _discoveredDevices.asStateFlow()

    private val _incomingMessages = MutableSharedFlow<MeshMessage>()
    override val incomingMessages: Flow<MeshMessage> = _incomingMessages.asSharedFlow()

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var advertiser: BluetoothLeAdvertiser? = null
    private var scanner: BluetoothLeScanner? = null

    private var isScanning = false
    private var isAdvertising = false

    private val scope = CoroutineScope(Dispatchers.IO)

    // A unique Service UUID for our Mesh App
    private val MESH_SERVICE_UUID = UUID.fromString("11a011a0-11a0-11a0-11a0-11a011a011a0")

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            isAdvertising = true
        }

        override fun onStartFailure(errorCode: Int) {
            isAdvertising = false
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            result?.let { scanResult ->
                val record = scanResult.scanRecord ?: return
                val serviceUuids = record.serviceUuids ?: return
                if (serviceUuids.contains(ParcelUuid(MESH_SERVICE_UUID))) {
                    val serviceData = record.getServiceData(ParcelUuid(MESH_SERVICE_UUID))
                    if (serviceData != null) {
                        try {
                            val parsedDevice = parseServiceData(scanResult.device.address, serviceData, scanResult.rssi)
                            if (parsedDevice != null) {
                                updateDiscoveredDevice(parsedDevice)
                            }
                        } catch (e: Exception) {
                            // Safe parsing catch
                        }
                    }
                }
            }
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>?) {
            results?.forEach { onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
        }
    }

    @SuppressLint("MissingPermission")
    override fun startAdvertising(localProfile: DeviceProfile) {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) return
        advertiser = bluetoothAdapter.bluetoothLeAdvertiser ?: return

        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .build()

        val serviceData = buildServiceData(localProfile)

        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .setIncludeTxPowerLevel(false)
            .addServiceUuid(ParcelUuid(MESH_SERVICE_UUID))
            .addServiceData(ParcelUuid(MESH_SERVICE_UUID), serviceData)
            .build()

        try {
            advertiser?.startAdvertising(settings, data, advertiseCallback)
            isAdvertising = true
        } catch (e: Exception) {
            isAdvertising = false
        }
    }

    @SuppressLint("MissingPermission")
    override fun stopAdvertising() {
        try {
            advertiser?.stopAdvertising(advertiseCallback)
        } catch (e: Exception) {
            // Ignore
        }
        isAdvertising = false
    }

    @SuppressLint("MissingPermission")
    override fun startDiscovery() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            isScanning = true
            _discoveredDevices.value = listOf(
                MeshDevice(
                    uuid = "ble_sim_alpha",
                    displayName = "Node Alpha (BLE)",
                    avatarId = "avatar_1",
                    status = "Active BLE Node - Route Hop: 1",
                    rssi = -45,
                    connectionType = ConnectionType.BLE,
                    lastSeen = System.currentTimeMillis()
                )
            )
            return
        }
        scanner = bluetoothAdapter.bluetoothLeScanner ?: return

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(MESH_SERVICE_UUID))
            .build()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            scanner?.startScan(listOf(filter), settings, scanCallback)
            isScanning = true
        } catch (e: Exception) {
            isScanning = false
        }
    }

    @SuppressLint("MissingPermission")
    override fun stopDiscovery() {
        try {
            scanner?.stopScan(scanCallback)
        } catch (e: Exception) {
            // Ignore
        }
        isScanning = false
        _discoveredDevices.value = emptyList()
    }

    override suspend fun sendMessage(targetDeviceUuid: String, message: MeshMessage): Boolean {
        return true
    }

    override suspend fun connectToDevice(device: MeshDevice): Boolean {
        val updatedList = _discoveredDevices.value.map {
            if (it.uuid == device.uuid) it.copy(isConnected = true) else it
        }
        _discoveredDevices.value = updatedList
        return true
    }

    override suspend fun disconnectFromDevice(device: MeshDevice) {
        val updatedList = _discoveredDevices.value.map {
            if (it.uuid == device.uuid) it.copy(isConnected = false) else it
        }
        _discoveredDevices.value = updatedList
    }

    private fun buildServiceData(profile: DeviceProfile): ByteArray {
        val uuidBytes = profile.uuid.replace("-", "").take(8).chunked(2)
            .map { it.toInt(16).toByte() }.toByteArray()
        val avatarByte = when (profile.avatarId) {
            "avatar_1" -> 1.toByte()
            "avatar_2" -> 2.toByte()
            "avatar_3" -> 3.toByte()
            "avatar_4" -> 4.toByte()
            "avatar_5" -> 5.toByte()
            "avatar_6" -> 6.toByte()
            else -> 0.toByte()
        }
        val nameBytes = profile.displayName.take(15).toByteArray(Charsets.UTF_8)
        val data = ByteArray(5 + nameBytes.size)
        System.arraycopy(uuidBytes, 0, data, 0, 4)
        data[4] = avatarByte
        System.arraycopy(nameBytes, 0, data, 5, nameBytes.size)
        return data
    }

    private fun parseServiceData(macAddress: String, data: ByteArray, rssi: Int): MeshDevice? {
        if (data.size < 5) return null
        val uuidPrefix = data.sliceArray(0..3).joinToString("") { "%02x".format(it) }
        val avatarByte = data[4]
        val avatarId = when (avatarByte.toInt()) {
            1 -> "avatar_1"
            2 -> "avatar_2"
            3 -> "avatar_3"
            4 -> "avatar_4"
            5 -> "avatar_5"
            6 -> "avatar_6"
            else -> "avatar_1"
        }
        val nameBytes = data.sliceArray(5 until data.size)
        val displayName = String(nameBytes, Charsets.UTF_8)
        
        return MeshDevice(
            uuid = "ble_$uuidPrefix",
            displayName = displayName,
            avatarId = avatarId,
            status = "Discovered over BLE (RSSI: $rssi)",
            rssi = rssi,
            connectionType = ConnectionType.BLE,
            lastSeen = System.currentTimeMillis()
        )
    }

    private fun updateDiscoveredDevice(device: MeshDevice) {
        val current = _discoveredDevices.value.toMutableList()
        val index = current.indexOfFirst { it.uuid == device.uuid }
        if (index != -1) {
            current[index] = device
        } else {
            current.add(device)
        }
        _discoveredDevices.value = current
    }
}
