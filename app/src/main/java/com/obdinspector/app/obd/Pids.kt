package com.obdinspector.app.obd

import com.obdinspector.app.i18n.tr

/** Un dato en vivo del modo 01 con su fórmula de decodificación (SAE J1979). */
data class LivePid(
    val pid: Int,
    val key: String,
    val decimals: Int,
    val decode: (IntArray) -> Double?,
)

/** Etiqueta (en español e inglés), unidad y decimales de cada dato. */
data class Meta(val labelEs: String, val labelEn: String, val unit: String, val decimals: Int) {
    val label: String get() = tr(labelEs, labelEn)
}

object Pids {
    private fun a(d: IntArray): Int? = d.getOrNull(0)
    private fun ab(d: IntArray): Int? = if (d.size >= 2) d[0] * 256 + d[1] else null

    /** Datos del panel en vivo. Solo se consultan los que el coche declara como soportados. */
    val live: List<LivePid> = listOf(
        LivePid(0x0C, "rpm", 0) { d -> ab(d)?.let { it / 4.0 } },
        LivePid(0x0D, "speed", 0) { d -> a(d)?.toDouble() },
        LivePid(0x05, "coolant", 0) { d -> a(d)?.let { it - 40.0 } },
        LivePid(0x5C, "oil", 0) { d -> a(d)?.let { it - 40.0 } },
        LivePid(0x0B, "map", 0) { d -> a(d)?.toDouble() },
        LivePid(0x04, "load", 0) { d -> a(d)?.let { it * 100.0 / 255 } },
        LivePid(0x11, "throttle", 0) { d -> a(d)?.let { it * 100.0 / 255 } },
        LivePid(0x0F, "iat", 0) { d -> a(d)?.let { it - 40.0 } },
        LivePid(0x06, "stft1", 1) { d -> a(d)?.let { (it - 128) * 100.0 / 128 } },
        LivePid(0x07, "ltft1", 1) { d -> a(d)?.let { (it - 128) * 100.0 / 128 } },
        LivePid(0x42, "voltage_ecu", 2) { d -> ab(d)?.let { it / 1000.0 } },
    )

    // PIDs del modo 01 usados en el diagnóstico
    const val MONITOR_STATUS = 0x01
    const val DIST_WITH_MIL = 0x21
    const val WARMUPS_SINCE_CLEAR = 0x30
    const val DIST_SINCE_CLEAR = 0x31
    const val BARO = 0x33
    const val TIME_WITH_MIL = 0x4D
    const val TIME_SINCE_CLEAR = 0x4E
    const val ODOMETER = 0xA6

    /** Etiquetas de todo lo que puede aparecer en pantalla o en el informe, incluidos datos derivados. */
    val meta: Map<String, Meta> = mapOf(
        "rpm" to Meta("RPM", "RPM", "rpm", 0),
        "speed" to Meta("Velocidad", "Speed", "km/h", 0),
        "coolant" to Meta("Refrigerante", "Coolant", "°C", 0),
        "oil" to Meta("Aceite", "Oil", "°C", 0),
        "map" to Meta("Admisión (MAP)", "Intake (MAP)", "kPa", 0),
        "load" to Meta("Carga motor", "Engine load", "%", 0),
        "throttle" to Meta("Acelerador", "Throttle", "%", 0),
        "iat" to Meta("Aire admisión", "Intake air", "°C", 0),
        "stft1" to Meta("Ajuste corto B1", "Short trim B1", "%", 1),
        "ltft1" to Meta("Ajuste largo B1", "Long trim B1", "%", 1),
        "voltage_ecu" to Meta("Tensión ECU", "ECU voltage", "V", 2),
        "boost" to Meta("Turbo", "Boost", "bar", 2),
        "voltage_bat" to Meta("Batería", "Battery", "V", 1),
        "baro" to Meta("Presión atmosférica", "Barometric pressure", "kPa", 0),
    )

    /** Orden de las tarjetas del panel. */
    val dashboardOrder = listOf(
        "rpm", "speed", "coolant", "oil", "boost", "map", "load", "throttle",
        "iat", "stft1", "ltft1", "voltage_bat", "voltage_ecu",
    )
}
