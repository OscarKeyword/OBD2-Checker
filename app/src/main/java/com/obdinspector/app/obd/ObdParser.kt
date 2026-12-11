package com.obdinspector.app.obd

import com.obdinspector.app.i18n.tr

/** Monitor de preparación. El nombre se traduce al mostrarlo, así sigue el idioma activo. */
data class Monitor(val key: String, val complete: Boolean) {
    val name: String get() = MonitorNames.name(key)
}

object MonitorNames {
    private val names = mapOf(
        "misfire" to ("Fallos de encendido" to "Misfire"),
        "fuel" to ("Sistema de combustible" to "Fuel system"),
        "components" to ("Componentes" to "Components"),
        "catalyst" to ("Catalizador" to "Catalyst"),
        "heated_catalyst" to ("Catalizador calefactado" to "Heated catalyst"),
        "evap" to ("Sistema EVAP (vapores)" to "EVAP system"),
        "secondary_air" to ("Aire secundario" to "Secondary air"),
        "o2" to ("Sonda lambda" to "Oxygen sensor"),
        "o2_heater" to ("Calentador sonda lambda" to "Oxygen sensor heater"),
        "egr" to ("EGR / distribución variable" to "EGR / VVT"),
        "nmhc" to ("Catalizador NMHC" to "NMHC catalyst"),
        "nox" to ("Catalizador NOx / SCR" to "NOx / SCR catalyst"),
        "boost" to ("Presión de sobrealimentación (turbo)" to "Boost pressure"),
        "exhaust_sensor" to ("Sensor de gases de escape" to "Exhaust gas sensor"),
        "dpf" to ("Filtro de partículas (DPF)" to "Particulate filter (DPF)"),
    )

    fun name(key: String): String = names[key]?.let { tr(it.first, it.second) } ?: key
}

data class MonitorStatus(
    val milOn: Boolean,
    val dtcCount: Int,
    val diesel: Boolean,
    val monitors: List<Monitor>,
) {
    val incomplete: List<Monitor> get() = monitors.filter { !it.complete }
}

/** Traduce las respuestas de texto del ELM327 a datos. */
object ObdParser {

    private val framePrefix = Regex("^[0-9A-F]:\\s*")
    private val hexOnly = Regex("^[0-9A-Fa-f]+$")

    fun isNoData(raw: String): Boolean {
        val r = raw.uppercase()
        return r.isBlank() || "NO DATA" in r || "UNABLE TO CONNECT" in r || "ERROR" in r ||
            "STOPPED" in r || "?" in r || "BUFFER FULL" in r
    }

    /**
     * Divide la respuesta en líneas de bytes. Quita los prefijos de trama ISO-TP ("0:", "1:"…)
     * y descarta la línea con el número de bytes que precede a una respuesta multitrama ("014").
     */
    fun lines(raw: String): List<List<Int>> =
        raw.split('\r', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("SEARCHING") && !it.startsWith("BUS INIT") && it != "OK" }
            .mapNotNull { line ->
                val m = framePrefix.find(line)
                val body = if (m != null) line.substring(m.range.last + 1) else line
                val compact = body.replace(" ", "")
                when {
                    !compact.matches(hexOnly) -> null
                    m == null && compact.length <= 3 -> null // línea de longitud ISO-TP
                    compact.length % 2 != 0 -> null
                    else -> compact.chunked(2).map { it.toInt(16) }
                }
            }

    private fun isMulti(raw: String) = raw.split('\r', '\n').any { framePrefix.containsMatchIn(it.trim()) }

    private fun indexOfPair(b: List<Int>, first: Int, second: Int): Int {
        for (i in 0 until b.size - 1) if (b[i] == first && b[i + 1] == second) return i
        return -1
    }

    /** Bytes de datos (A, B, C…) de una respuesta del modo 01 para un PID concreto. */
    fun mode01Data(raw: String, pid: Int): IntArray? {
        if (isNoData(raw)) return null
        val ls = if (isMulti(raw)) listOf(lines(raw).flatten()) else lines(raw)
        for (b in ls) {
            val i = indexOfPair(b, 0x41, pid)
            if (i >= 0 && b.size > i + 2) return b.subList(i + 2, b.size).toIntArray()
        }
        return null
    }

    /** Bitmap de PIDs soportados (respuestas a 0100, 0120, 0140…). */
    fun supportedPids(data: IntArray, base: Int): Set<Int> {
        val out = mutableSetOf<Int>()
        for (i in 0 until 32) {
            val byte = data.getOrNull(i / 8) ?: break
            if (byte and (0x80 shr (i % 8)) != 0) out += base + i + 1
        }
        return out
    }

    /**
     * Códigos de avería de los modos 03 (guardados), 07 (pendientes) y 0A (permanentes).
     * responseByte = 0x43, 0x47 o 0x4A.
     */
    fun dtcs(raw: String, responseByte: Int): List<String> {
        if (isNoData(raw)) return emptyList()
        val chunks = if (isMulti(raw)) listOf(lines(raw).flatten()) else lines(raw)
        val result = mutableListOf<String>()
        for (c in chunks) {
            if (c.isEmpty() || c[0] != responseByte) continue
            var data = c.drop(1)
            // En CAN el primer byte es el número de códigos: queda un número impar de bytes
            if (data.size % 2 == 1) data = data.drop(1)
            for (k in 0 until data.size / 2) {
                val a = data[2 * k]
                val b = data[2 * k + 1]
                if (a == 0 && b == 0) continue
                result += decodeDtc(a, b)
            }
        }
        return result.distinct()
    }

    fun decodeDtc(a: Int, b: Int): String {
        val letter = "PCBU"[(a shr 6) and 0x03]
        val d1 = (a shr 4) and 0x03
        val d2 = a and 0x0F
        return "%c%d%X%02X".format(letter, d1, d2, b)
    }

    /** VIN del modo 09 PID 02 (no todos los coches lo devuelven, sobre todo los anteriores a ~2008). */
    fun vin(raw: String): String? {
        if (isNoData(raw)) return null
        val bytes = mutableListOf<Int>()
        if (isMulti(raw)) {
            val f = lines(raw).flatten()
            val i = indexOfPair(f, 0x49, 0x02)
            if (i >= 0) bytes += f.drop(i + 3)
        } else {
            for (l in lines(raw)) {
                val i = indexOfPair(l, 0x49, 0x02)
                if (i >= 0) bytes += l.drop(i + 3)
            }
        }
        val s = bytes.filter { it in 0x30..0x5A }.map { it.toChar() }.joinToString("")
        return s.takeLast(17).takeIf { it.length == 17 }
    }

    private val sparkMonitors = listOf(
        "catalyst", "heated_catalyst", "evap", "secondary_air", null, "o2", "o2_heater", "egr",
    )
    private val dieselMonitors = listOf(
        "nmhc", "nox", null, "boost", null, "exhaust_sensor", "dpf", "egr",
    )

    /**
     * Modo 01 PID 01: testigo de avería, nº de códigos y estado de los monitores de preparación.
     * Un monitor "no completado" en varios sistemas es la huella típica de un borrado reciente.
     */
    fun monitorStatus(d: IntArray): MonitorStatus? {
        if (d.size < 4) return null
        val a = d[0]; val b = d[1]; val c = d[2]; val dd = d[3]
        val diesel = b and 0x08 != 0
        val list = mutableListOf<Monitor>()
        listOf("misfire", "fuel", "components").forEachIndexed { k, name ->
            if (b and (1 shl k) != 0) list += Monitor(name, b and (1 shl (k + 4)) == 0)
        }
        val names = if (diesel) dieselMonitors else sparkMonitors
        for (k in 0 until 8) {
            val name = names[k] ?: continue
            if (c and (1 shl k) != 0) list += Monitor(name, dd and (1 shl k) == 0)
        }
        return MonitorStatus(
            milOn = a and 0x80 != 0,
            dtcCount = a and 0x7F,
            diesel = diesel,
            monitors = list,
        )
    }

    /** Respuesta de ATRV, p. ej. "12.6V". */
    fun voltage(raw: String): Double? =
        raw.trim().uppercase().removeSuffix("V").trim().replace(',', '.').toDoubleOrNull()
}
