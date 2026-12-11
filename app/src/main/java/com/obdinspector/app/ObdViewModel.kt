package com.obdinspector.app

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.obdinspector.app.bt.BleElmConnection
import com.obdinspector.app.bt.ClassicElmConnection
import com.obdinspector.app.bt.ElmConnection
import com.obdinspector.app.i18n.tr
import com.obdinspector.app.inspection.CarInfo
import com.obdinspector.app.inspection.DiagnosticResult
import com.obdinspector.app.inspection.Phase
import com.obdinspector.app.inspection.Sample
import com.obdinspector.app.obd.ObdParser
import com.obdinspector.app.obd.Pids
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed interface ConnState {
    data object Disconnected : ConnState
    data class Connecting(val name: String) : ConnState
    data class Connected(val name: String, val transport: String, val protocol: String) : ConnState
    data class Failed(val message: String) : ConnState
}

/** Un adaptador que se puede elegir: emparejado en Ajustes (clásico) o encontrado al buscar (BLE). */
data class FoundDevice(val device: BluetoothDevice, val name: String, val ble: Boolean)

class ObdViewModel(app: Application) : AndroidViewModel(app) {

    private var conn: ElmConnection? = null
    private var pollJob: Job? = null
    private var baroKpa: Double? = null

    private val _connection = MutableStateFlow<ConnState>(ConnState.Disconnected)
    val connection: StateFlow<ConnState> = _connection.asStateFlow()

    private val _live = MutableStateFlow<Map<String, Double>>(emptyMap())
    val live: StateFlow<Map<String, Double>> = _live.asStateFlow()

    private val _supported = MutableStateFlow<Set<Int>>(emptySet())

    private val _diagnostic = MutableStateFlow<DiagnosticResult?>(null)
    val diagnostic: StateFlow<DiagnosticResult?> = _diagnostic.asStateFlow()

    private val _diagRunning = MutableStateFlow(false)
    val diagRunning: StateFlow<Boolean> = _diagRunning.asStateFlow()

    private val _phase = MutableStateFlow<Phase?>(null)
    val phase: StateFlow<Phase?> = _phase.asStateFlow()

    private val _samples = MutableStateFlow<List<Sample>>(emptyList())
    val samples: StateFlow<List<Sample>> = _samples.asStateFlow()

    private val _car = MutableStateFlow(CarInfo())
    val car: StateFlow<CarInfo> = _car.asStateFlow()

    // ---------------------------------------------------------------- Conexión

    private val adapter: BluetoothAdapter?
        get() = getApplication<Application>().getSystemService(BluetoothManager::class.java)?.adapter

    private val adapterHints = listOf("OBD", "ICAR", "VGATE", "VLINK", "V-LINK", "ELM", "OBDLINK", "KONNWEI", "VEEPEAK")
    private fun looksLikeAdapter(name: String) = adapterHints.any { name.uppercase().contains(it) }

    /** Dispositivos emparejados en Ajustes (adaptadores de Bluetooth clásico). */
    @SuppressLint("MissingPermission")
    fun pairedDevices(): List<FoundDevice> = try {
        adapter?.bondedDevices.orEmpty()
            .map { d ->
                FoundDevice(d, runCatching { d.name }.getOrNull() ?: d.address, ble = d.type == BluetoothDevice.DEVICE_TYPE_LE)
            }
            .sortedByDescending { looksLikeAdapter(it.name) }
    } catch (e: SecurityException) {
        emptyList()
    }

    // ---------------------------------------------------------------- Búsqueda BLE

    private val _scanResults = MutableStateFlow<List<FoundDevice>>(emptyList())
    val scanResults: StateFlow<List<FoundDevice>> = _scanResults.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private var scanCallback: ScanCallback? = null
    private var scanTimeout: Job? = null

    /** Busca adaptadores BLE cercanos durante 10 s. Los BLE no aparecen en "emparejados". */
    @SuppressLint("MissingPermission")
    fun startScan() {
        val scanner = adapter?.bluetoothLeScanner ?: return
        stopScan()
        _scanResults.value = emptyList()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val d = result.device
                val name = result.scanRecord?.deviceName ?: runCatching { d.name }.getOrNull() ?: return
                if (_scanResults.value.any { it.device.address == d.address }) return
                _scanResults.update { list ->
                    (list + FoundDevice(d, name, ble = true)).sortedByDescending { looksLikeAdapter(it.name) }
                }
            }

            override fun onScanFailed(errorCode: Int) {
                _scanning.value = false
            }
        }
        try {
            val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
            scanner.startScan(null, settings, cb)
        } catch (e: SecurityException) {
            return
        }
        scanCallback = cb
        _scanning.value = true
        scanTimeout = viewModelScope.launch {
            delay(10_000)
            stopScan()
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanTimeout?.cancel()
        scanTimeout = null
        scanCallback?.let { cb -> runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) } }
        scanCallback = null
        _scanning.value = false
    }

    // ---------------------------------------------------------------- Conexión

    /**
     * Elige el tipo de conexión: BLE si el dispositivo es BLE o salió de la búsqueda,
     * clásico si es clásico. Si el tipo es dudoso (dual o desconocido), prueba clásico y después BLE.
     */
    @SuppressLint("MissingPermission")
    fun connect(found: FoundDevice) {
        stopScan()
        disconnect()
        val device = found.device
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _connection.value = ConnState.Connecting(found.name)
            val candidates: List<() -> ElmConnection> = when {
                found.ble || device.type == BluetoothDevice.DEVICE_TYPE_LE -> listOf({ BleElmConnection(ctx, device) })
                device.type == BluetoothDevice.DEVICE_TYPE_CLASSIC -> listOf({ ClassicElmConnection(device) })
                else -> listOf({ ClassicElmConnection(device) }, { BleElmConnection(ctx, device) })
            }
            var lastError: Exception? = null
            for (make in candidates) {
                val c = make()
                try {
                    c.connect()
                    conn = c
                    break
                } catch (e: Exception) {
                    c.close()
                    lastError = e
                }
            }
            val c = conn
            if (c == null) {
                _connection.value = ConnState.Failed(lastError?.message ?: tr("No se pudo conectar", "Couldn't connect"))
                return@launch
            }
            try {
                _supported.value = readSupported(c)
                baroKpa = ObdParser.mode01Data(c.send("0133"), Pids.BARO)?.getOrNull(0)?.toDouble()
                _connection.value = ConnState.Connected(found.name, c.transport, c.protocol)
                startPolling(c)
            } catch (e: Exception) {
                c.close()
                conn = null
                _connection.value = ConnState.Failed(e.message ?: tr("No se pudo conectar", "Couldn't connect"))
            }
        }
    }

    fun disconnect() {
        pollJob?.cancel()
        pollJob = null
        conn?.close()
        conn = null
        _live.value = emptyMap()
        _phase.value = null
        _connection.value = ConnState.Disconnected
    }

    /** Lee los bitmaps 0100, 0120, 0140… para saber qué PIDs soporta el coche. */
    private suspend fun readSupported(c: ElmConnection): Set<Int> {
        val out = mutableSetOf<Int>()
        var base = 0x00
        while (base <= 0xC0) {
            val data = ObdParser.mode01Data(c.send("01%02X".format(base), 5000), base) ?: break
            val s = ObdParser.supportedPids(data, base)
            out += s
            if ((base + 0x20) !in s) break
            base += 0x20
        }
        return out
    }

    // ---------------------------------------------------------------- Panel en vivo

    private fun startPolling(c: ElmConnection) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            val supported = _supported.value
            val pids = Pids.live.filter { supported.isEmpty() || it.pid in supported }
            while (isActive) {
                try {
                    val values = mutableMapOf<String, Double>()
                    for (p in pids) {
                        val data = ObdParser.mode01Data(c.send("01%02X".format(p.pid)), p.pid) ?: continue
                        p.decode(data)?.let { values[p.key] = it }
                    }
                    ObdParser.voltage(c.send("ATRV"))?.let { values["voltage_bat"] = it }
                    val map = values["map"]
                    val baro = baroKpa
                    if (map != null && baro != null) values["boost"] = (map - baro) / 100.0

                    _live.value = values
                    _phase.value?.let { ph ->
                        _samples.update { it + Sample(System.currentTimeMillis(), ph, values.toMap()) }
                    }
                } catch (e: Exception) {
                    _connection.value = ConnState.Failed(tr("Conexión perdida: ", "Connection lost: ") + e.message)
                    conn?.close()
                    conn = null
                    break
                }
                delay(150)
            }
        }
    }

    // ---------------------------------------------------------------- Diagnóstico

    fun runDiagnostic() {
        val c = conn ?: return
        if (_diagRunning.value) return
        viewModelScope.launch {
            _diagRunning.value = true
            try {
                val sup = _supported.value
                fun has(pid: Int) = sup.isEmpty() || pid in sup

                val monitors = ObdParser.mode01Data(c.send("0101"), Pids.MONITOR_STATUS)
                    ?.let { ObdParser.monitorStatus(it) }
                val stored = ObdParser.dtcs(c.send("03", 6000), 0x43)
                val pending = ObdParser.dtcs(c.send("07", 6000), 0x47)
                val permanent = ObdParser.dtcs(c.send("0A", 6000), 0x4A)
                val vin = ObdParser.vin(c.send("0902", 6000))

                val distMil = if (has(Pids.DIST_WITH_MIL)) twoBytes(c, Pids.DIST_WITH_MIL) else null
                val warmups = if (has(Pids.WARMUPS_SINCE_CLEAR)) oneByte(c, Pids.WARMUPS_SINCE_CLEAR) else null
                val distClear = if (has(Pids.DIST_SINCE_CLEAR)) twoBytes(c, Pids.DIST_SINCE_CLEAR) else null
                val timeMil = if (has(Pids.TIME_WITH_MIL)) twoBytes(c, Pids.TIME_WITH_MIL) else null
                val timeClear = if (has(Pids.TIME_SINCE_CLEAR)) twoBytes(c, Pids.TIME_SINCE_CLEAR) else null
                val odo = if (Pids.ODOMETER in sup) {
                    ObdParser.mode01Data(c.send("01A6"), Pids.ODOMETER)?.takeIf { it.size >= 4 }?.let {
                        ((it[0].toLong() shl 24) + (it[1] shl 16) + (it[2] shl 8) + it[3]) / 10.0
                    }
                } else null

                _diagnostic.value = DiagnosticResult(
                    timestamp = System.currentTimeMillis(),
                    protocol = c.protocol,
                    vin = vin,
                    monitors = monitors,
                    stored = stored,
                    pending = pending,
                    permanent = permanent,
                    distSinceClearKm = distClear,
                    warmupsSinceClear = warmups,
                    minutesSinceClear = timeClear,
                    distWithMilKm = distMil,
                    minutesWithMil = timeMil,
                    ecuOdometerKm = odo,
                    supportedPids = sup,
                )
            } catch (e: Exception) {
                _connection.value = ConnState.Failed(tr("Error en diagnóstico: ", "Diagnostics error: ") + e.message)
            } finally {
                _diagRunning.value = false
            }
        }
    }

    private suspend fun oneByte(c: ElmConnection, pid: Int): Int? =
        ObdParser.mode01Data(c.send("01%02X".format(pid)), pid)?.getOrNull(0)

    private suspend fun twoBytes(c: ElmConnection, pid: Int): Int? =
        ObdParser.mode01Data(c.send("01%02X".format(pid)), pid)?.takeIf { it.size >= 2 }?.let { it[0] * 256 + it[1] }

    // ---------------------------------------------------------------- Inspección guiada

    fun startPhase(p: Phase) { _phase.value = p }
    fun stopPhase() { _phase.value = null }
    fun clearInspection() {
        _phase.value = null
        _samples.value = emptyList()
        _diagnostic.value = null
        _car.value = CarInfo()
    }

    fun updateCar(transform: (CarInfo) -> CarInfo) = _car.update(transform)

    override fun onCleared() {
        stopScan()
        disconnect()
        super.onCleared()
    }
}
