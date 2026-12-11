package com.obdinspector.app.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.obdinspector.app.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

/**
 * Bluetooth clásico (perfil SPP). El adaptador se empareja antes en Ajustes de Android
 * y la app abre un socket RFCOMM contra él, como hacen la mayoría de lectores OBD.
 */
@SuppressLint("MissingPermission")
class ClassicElmConnection(private val device: BluetoothDevice) : ElmConnection() {

    override val transport = "Bluetooth"

    private var socket: BluetoothSocket? = null

    override suspend fun open() = withContext(Dispatchers.IO) {
        socket = try {
            device.createRfcommSocketToServiceRecord(SPP_UUID).also { it.connect() }
        } catch (e: IOException) {
            // Algunos clones solo aceptan conexión "insegura"
            device.createInsecureRfcommSocketToServiceRecord(SPP_UUID).also { it.connect() }
        }
    }

    override suspend fun exchange(cmd: String, timeoutMs: Long): String = withContext(Dispatchers.IO) {
        val s = socket ?: throw IOException(tr("Adaptador no conectado", "Adapter not connected"))
        val input = s.inputStream
        val output = s.outputStream

        while (input.available() > 0) input.read() // descarta restos

        output.write((cmd + "\r").toByteArray(Charsets.US_ASCII))
        output.flush()

        val sb = StringBuilder()
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (input.available() > 0) {
                val c = input.read()
                if (c == -1) throw IOException(tr("Conexión cerrada", "Connection closed"))
                if (c.toChar() == '>') break
                sb.append(c.toChar())
            } else {
                delay(8)
            }
        }
        sb.toString()
    }

    override fun close() {
        runCatching { socket?.close() }
        socket = null
    }

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
