package com.obdinspector.app.inspection

import com.obdinspector.app.i18n.tr
import com.obdinspector.app.obd.MonitorStatus

/** Fases de la prueba guiada, inspiradas en una inspección pre-compra de taller. */
enum class Phase(
    private val titleEs: String, private val titleEn: String,
    private val instructionsEs: String, private val instructionsEn: String,
) {
    CONTACTO(
        "1. Contacto sin arrancar", "1. Ignition on, engine off",
        "Antes de nada, toca el motor o el capó: debería estar frío. Pon el contacto SIN arrancar. " +
            "Se registran la temperatura inicial del refrigerante y la tensión de la batería en reposo. 30 s bastan.",
        "First, touch the engine or bonnet: it should be cold. Turn the ignition on WITHOUT starting the engine. " +
            "The initial coolant temperature and resting battery voltage are recorded. 30 s is enough.",
    ),
    RALENTI(
        "2. Arranque en frío y ralentí", "2. Cold start and idle",
        "Arranca y deja el motor al ralentí 3-5 minutos sin tocar nada. Escucha ruidos al arrancar, " +
            "mira si sale humo azul (aceite) o blanco persistente (refrigerante) por el escape.",
        "Start the engine and let it idle for 3-5 minutes without touching anything. Listen for noises on start-up " +
            "and check the exhaust for blue smoke (oil) or persistent white smoke (coolant).",
    ),
    CARRETERA(
        "3. Prueba en carretera", "3. Road test",
        "Conduce al menos 15 minutos: ciudad, alguna aceleración fuerte en 2.ª/3.ª y algo de vía rápida. " +
            "Prueba los frenos y fíjate en tirones al cambiar de marcha.",
        "Drive for at least 15 minutes: town, some hard acceleration in 2nd/3rd gear and some highway. " +
            "Test the brakes and watch for jerks when changing gear.",
    );

    val title: String get() = tr(titleEs, titleEn)
    val instructions: String get() = tr(instructionsEs, instructionsEn)
}

data class Sample(val t: Long, val phase: Phase, val values: Map<String, Double>)

data class Stat(val min: Double, val max: Double, val avg: Double, val n: Int)

data class DiagnosticResult(
    val timestamp: Long,
    val protocol: String,
    val vin: String?,
    val monitors: MonitorStatus?,
    val stored: List<String>,
    val pending: List<String>,
    val permanent: List<String>,
    val distSinceClearKm: Int?,
    val warmupsSinceClear: Int?,
    val minutesSinceClear: Int?,
    val distWithMilKm: Int?,
    val minutesWithMil: Int?,
    val ecuOdometerKm: Double?,
    val supportedPids: Set<Int>,
)

/** Datos que introduce el usuario a mano. */
data class CarInfo(
    val makeModel: String = "",
    val year: String = "",
    val plate: String = "",
    val vinPlate: String = "",
    val dashKm: String = "",
    val price: String = "",
    val currency: Currency = Currency.EUR,
    val location: String = "",
    val notes: String = "",
)

/** Monedas disponibles para el precio pedido. Para añadir otra, basta con una línea nueva aquí. */
enum class Currency(val code: String, val symbol: String, private val nameEs: String, private val nameEn: String) {
    EUR("EUR", "€", "Euros", "Euros"),
    AUD("AUD", "$", "Dólares australianos", "Australian dollars");

    val label: String get() = tr(nameEs, nameEn)

    /** Precio con su moneda para el informe, p. ej. "15000 €" o "15000 $ (AUD)". */
    fun format(amount: String): String = when (this) {
        EUR -> "$amount €"
        AUD -> "$amount $ (AUD)"
    }
}

enum class Severity(private val es: String, private val en: String) {
    ALERTA("ALERTA", "ALERT"), AVISO("AVISO", "WARNING"), OK("OK", "OK");

    val label: String get() = tr(es, en)
}

data class Finding(val severity: Severity, val title: String, val detail: String)

fun List<Sample>.stat(key: String): Stat? {
    val v = mapNotNull { it.values[key] }
    if (v.isEmpty()) return null
    return Stat(v.min(), v.max(), v.average(), v.size)
}
