package com.obdinspector.app.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.os.Build
import com.obdinspector.app.i18n.tr
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

/**
 * Bluetooth Low Energy (BLE). Los adaptadores BLE no se emparejan en Ajustes:
 * la app los encuentra buscando y se conecta por GATT.
 *
 * Cada fabricante usa un "servicio" distinto para el puerto serie virtual. Se prueban primero
 * los conocidos (Vgate, OBDLink y clones habituales) y, si no hay ninguno, se busca de forma
 * genérica un servicio que tenga una característica para escribir y otra que notifique.
 */
@SuppressLint("MissingPermission")
class BleElmConnection(
    private val context: Context,
    private val device: BluetoothDevice,
) : ElmConnection() {

    override val transport = "BLE"

    private var gatt: BluetoothGatt? = null
    private var writeChar: BluetoothGattCharacteristic? = null

    private val rx = StringBuilder()
    private val rxLock = Any()

    @Volatile private var connected = false
    @Volatile private var connectWait: CompletableDeferred<Unit>? = null
    @Volatile private var servicesWait: CompletableDeferred<Unit>? = null
    @Volatile private var descriptorWait: CompletableDeferred<Unit>? = null
    @Volatile private var writeWait: CompletableDeferred<Unit>? = null

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                connected = true
                connectWait?.complete(Unit)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                connected = false
                val e = IOException(tr("Conexión BLE cerrada (código $status)", "BLE connection closed (code $status)"))
                listOf(connectWait, servicesWait, descriptorWait, writeWait).forEach { it?.completeExceptionally(e) }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) servicesWait?.complete(Unit)
            else servicesWait?.completeExceptionally(IOException(tr("No se pudieron leer los servicios BLE ($status)", "Couldn't read BLE services ($status)")))
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            descriptorWait?.complete(Unit)
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            writeWait?.complete(Unit)
        }

        // Android 13+
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            append(value)
        }

        // Android 12 o anterior
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            c.value?.let { append(it) }
        }
    }

    private fun append(bytes: ByteArray) {
        synchronized(rxLock) { rx.append(String(bytes, Charsets.US_ASCII)) }
    }

    override suspend fun open() {
        val connWait = CompletableDeferred<Unit>().also { connectWait = it }
        gatt = withContext(Dispatchers.Main) {
            device.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE)
        }
        connWait.awaitOr(15_000, tr("El adaptador BLE no responde. Comprueba que el contacto está puesto.", "The BLE adapter isn't responding. Check the ignition is on."))

        delay(300) // algunos adaptadores necesitan un momento antes de enumerar servicios
        val svcWait = CompletableDeferred<Unit>().also { servicesWait = it }
        val g = gatt ?: throw IOException(tr("Conexión BLE cerrada", "BLE connection closed"))
        if (!g.discoverServices()) throw IOException(tr("No se pudieron leer los servicios BLE", "Couldn't read BLE services"))
        svcWait.awaitOr(10_000, tr("El adaptador BLE no devolvió sus servicios", "The BLE adapter didn't return its services"))

        val (notifyChar, wChar) = findCharacteristics(g)
            ?: throw IOException(tr("Este dispositivo no parece un adaptador OBD2 BLE", "This device doesn't look like a BLE OBD2 adapter"))
        writeChar = wChar
        enableNotifications(g, notifyChar)
    }

    private fun findCharacteristics(g: BluetoothGatt): Pair<BluetoothGattCharacteristic, BluetoothGattCharacteristic>? {
        for ((service, notify, write) in KNOWN) {
            val svc = g.getService(service) ?: continue
            val n = svc.getCharacteristic(notify) ?: continue
            val w = svc.getCharacteristic(write) ?: continue
            return n to w
        }
        for (svc in g.services) {
            // Servicios estándar 0x1800-0x180F (nombre, batería, información…): no son el puerto serie
            if (svc.uuid.toString().lowercase().startsWith("0000180")) continue
            val n = svc.characteristics.firstOrNull {
                it.properties and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
            }
            val w = svc.characteristics.firstOrNull {
                it.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
            }
            if (n != null && w != null) return n to w
        }
        return null
    }

    @Suppress("DEPRECATION")
    private suspend fun enableNotifications(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
        if (!g.setCharacteristicNotification(c, true)) throw IOException(tr("No se pudieron activar las notificaciones BLE", "Couldn't enable BLE notifications"))
        val desc = c.getDescriptor(CCCD) ?: return
        val value = if (c.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0)
            BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        else
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE

        val wait = CompletableDeferred<Unit>().also { descriptorWait = it }
        val ok = if (Build.VERSION.SDK_INT >= 33) {
            g.writeDescriptor(desc, value) == BluetoothStatusCodes.SUCCESS
        } else {
            desc.value = value
            g.writeDescriptor(desc)
        }
        if (!ok) throw IOException(tr("No se pudieron activar las notificaciones BLE", "Couldn't enable BLE notifications"))
        wait.awaitOr(5_000, tr("El adaptador BLE no confirmó las notificaciones", "The BLE adapter didn't confirm notifications"))
    }

    override suspend fun exchange(cmd: String, timeoutMs: Long): String {
        val g = gatt ?: throw IOException(tr("Adaptador no conectado", "Adapter not connected"))
        val c = writeChar ?: throw IOException(tr("Adaptador no conectado", "Adapter not connected"))
        if (!connected) throw IOException(tr("Conexión BLE perdida", "BLE connection lost"))

        synchronized(rxLock) { rx.setLength(0) }

        // El tamaño de paquete BLE por defecto es de 20 bytes
        val bytes = (cmd + "\r").toByteArray(Charsets.US_ASCII)
        var i = 0
        while (i < bytes.size) {
            write(g, c, bytes.copyOfRange(i, minOf(i + 20, bytes.size)))
            i += 20
        }

        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            synchronized(rxLock) {
                val p = rx.indexOf(">")
                if (p >= 0) return rx.substring(0, p)
            }
            if (!connected) throw IOException(tr("Conexión BLE perdida", "BLE connection lost"))
            delay(10)
        }
        return synchronized(rxLock) { rx.toString() }
    }

    @Suppress("DEPRECATION")
    private suspend fun write(g: BluetoothGatt, c: BluetoothGattCharacteristic, data: ByteArray) {
        val type = if (c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0)
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        else
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE

        val wait = CompletableDeferred<Unit>().also { writeWait = it }
        val ok = if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(c, data, type) == BluetoothStatusCodes.SUCCESS
        } else {
            c.writeType = type
            c.value = data
            g.writeCharacteristic(c)
        }
        if (!ok) throw IOException(tr("No se pudo enviar el comando por BLE", "Couldn't send the command over BLE"))
        wait.awaitOr(2_000, tr("El adaptador BLE no confirmó el envío", "The BLE adapter didn't confirm the write"))
    }

    override fun close() {
        connected = false
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
        gatt = null
        writeChar = null
    }

    companion object {
        private fun uuid16(short: Int): UUID =
            UUID.fromString("0000%04x-0000-1000-8000-00805f9b34fb".format(short))

        private val CCCD: UUID = uuid16(0x2902)

        /** (servicio, característica de notificación, característica de escritura) */
        private val KNOWN = listOf(
            // Vgate iCar Pro BLE 4.0
            Triple(
                UUID.fromString("e7810a71-73ae-499d-8c15-faa9aef0c3f2"),
                UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"),
                UUID.fromString("bef8d6c9-9c21-4c9e-b632-bd58c1009f9f"),
            ),
            // OBDLink CX y muchos clones ELM327 BLE
            Triple(uuid16(0xFFF0), uuid16(0xFFF1), uuid16(0xFFF2)),
            // Módulos tipo HM-10
            Triple(uuid16(0xFFE0), uuid16(0xFFE1), uuid16(0xFFE1)),
        )
    }
}
