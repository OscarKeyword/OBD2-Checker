package com.obdinspector.app.bt

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/**
 * Conexión con un adaptador ELM327, independiente del tipo de Bluetooth.
 * - ClassicElmConnection: Bluetooth clásico (SPP), p. ej. Vgate iCar Pro Bluetooth 3.0.
 * - BleElmConnection: Bluetooth Low Energy, p. ej. Vgate iCar Pro BLE 4.0 u OBDLink CX
 *   (los que también funcionan con iPhone).
 * Por encima, el protocolo es el mismo: comandos de texto terminados en '\r'
 * y respuestas que terminan con el prompt '>'.
 */
abstract class ElmConnection {

    private val mutex = Mutex()

    /** "BLE" o "Bluetooth", para mostrarlo en la barra de conexión. */
    abstract val transport: String

    /** Protocolo OBD detectado (respuesta de ATDPN), p. ej. "6" = ISO 15765-4 CAN 11 bit 500 kbps. */
    var protocol: String = "?"
        private set

    protected abstract suspend fun open()

    /** Envía un comando y devuelve el texto recibido hasta el prompt '>' (sin incluirlo). */
    protected abstract suspend fun exchange(cmd: String, timeoutMs: Long): String

    abstract fun close()

    suspend fun connect() {
        open()
        initElm()
    }

    /**
     * Protegido con un mutex: el panel en vivo y el diagnóstico pueden pedir datos a la vez
     * y el ELM327 solo atiende un comando cada vez.
     */
    suspend fun send(cmd: String, timeoutMs: Long = 2500): String = mutex.withLock {
        exchange(cmd, timeoutMs).replace("\u0000", "")
    }

    private suspend fun initElm() {
        send("ATZ", 4000)      // reset
        delay(800)
        send("ATE0")           // sin eco
        send("ATL0")           // sin saltos de línea extra
        send("ATS1")           // espacios entre bytes
        send("ATH0")           // sin cabeceras
        send("ATAT1")          // timeout adaptativo
        send("ATSP0")          // detección automática de protocolo
        send("0100", 12000)    // fuerza la búsqueda de protocolo (puede tardar)
        protocol = send("ATDPN").trim().removePrefix("A").ifBlank { "?" }
    }
}

/** Espera un evento del Bluetooth con límite de tiempo y un mensaje de error comprensible. */
internal suspend fun <T> CompletableDeferred<T>.awaitOr(timeoutMs: Long, message: String): T =
    withTimeoutOrNull(timeoutMs) { await() } ?: throw IOException(message)
