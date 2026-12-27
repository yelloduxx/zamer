package dev.bezh.zamer.ble

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.ParcelUuid
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class FoundDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val device: BluetoothDevice,
)

class RangefinderScanner(private val context: Context) {

    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    val isBluetoothOn: Boolean get() = adapter?.isEnabled == true

    fun scan(): Flow<FoundDevice> = callbackFlow {
        val scanner = adapter?.bluetoothLeScanner
        if (scanner == null) {
            close(IllegalStateException("Bluetooth is unavailable"))
            return@callbackFlow
        }
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                result.toRangefinder()?.let { trySend(it) }
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { r -> r.toRangefinder()?.let { trySend(it) } }
            }

            override fun onScanFailed(errorCode: Int) {
                close(IllegalStateException("Scan failed ($errorCode)"))
            }
        }
        scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback)
        awaitClose { scanner.stopScan(callback) }
    }

    private fun ScanResult.toRangefinder(): FoundDevice? {
        val record = scanRecord ?: return null
        val name = record.deviceName ?: cachedName(device) ?: ""
        val xiaomi = record.getServiceData(ParcelUuid(Uuids.XIAOMI_SERVICE))
        val product = xiaomi?.takeIf { it.size >= 4 }?.let(::productId)
        if (!name.startsWith(NAME_PREFIX, ignoreCase = true) && product !in KNOWN_PRODUCT_IDS) return null
        val model = if (product == XIAOMI_ID) "Xiaomi MJJGCJYD001QW" else "HOTO QWCJY001"
        return FoundDevice(device.address, name.ifEmpty { model }, rssi, device)
    }

    private fun cachedName(device: BluetoothDevice): String? =
        if (context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED) device.name else null

    private fun productId(serviceData: ByteArray) =
        (serviceData[2].toInt() and 0xFF) or ((serviceData[3].toInt() and 0xFF) shl 8)

    private companion object {
        const val NAME_PREFIX = "xiaojiang"
        // 0x09E2: HOTO QWCJY001. 0x0D1F: Xiaomi MJJGCJYD001QW, advertised as "xjiang.light.0003".
        const val XIAOMI_ID = 0x0D1F
        val KNOWN_PRODUCT_IDS = setOf(0x09E2, XIAOMI_ID)
    }
}
