package com.obdinspector.app.inspection

import com.obdinspector.app.i18n.tr
import com.obdinspector.app.obd.DtcDictionary
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Motor de reglas offline: no necesita conexión ni IA.
 * Los umbrales son conservadores y genéricos; el informe exportado deja que una IA o un mecánico
 * los afine para la marca y el modelo concretos. Los textos salen en el idioma activo.
 */
object Rules {

    fun analyze(diag: DiagnosticResult?, samples: List<Sample>, car: CarInfo): List<Finding> {
        val f = mutableListOf<Finding>()
        diagnosticRules(diag, car, f)
        liveRules(samples, f)
        return f.sortedBy { it.severity.ordinal }
    }

    private fun codes(list: List<String>) = list.joinToString("\n") { "$it – ${DtcDictionary.describe(it)}" }

    private fun diagnosticRules(d: DiagnosticResult?, car: CarInfo, f: MutableList<Finding>) {
        if (d == null) {
            f += Finding(Severity.AVISO, tr("Diagnóstico no realizado", "Diagnostics not run"),
                tr("Ejecuta el diagnóstico desde la pestaña Diagnóstico.", "Run the diagnostics from the Diagnostics tab."))
            return
        }

        // --- Testigo y códigos
        val mon = d.monitors
        if (mon?.milOn == true) {
            f += Finding(Severity.ALERTA, tr("Testigo de avería encendido", "Check engine light on"),
                tr("La centralita tiene el testigo (MIL) activado.", "The ECU has the malfunction indicator lamp (MIL) on."))
        }
        if (d.stored.isNotEmpty()) {
            f += Finding(Severity.ALERTA, tr("Códigos de avería guardados (${d.stored.size})", "Stored fault codes (${d.stored.size})"), codes(d.stored))
        }
        if (d.permanent.isNotEmpty()) {
            f += Finding(Severity.ALERTA, tr("Códigos permanentes (${d.permanent.size})", "Permanent codes (${d.permanent.size})"),
                tr("No se pueden borrar con un escáner: el fallo sigue sin repararse.\n", "They can't be cleared with a scanner: the fault is still unrepaired.\n") +
                    codes(d.permanent))
        }
        if (d.pending.isNotEmpty()) {
            f += Finding(Severity.AVISO, tr("Códigos pendientes (${d.pending.size})", "Pending codes (${d.pending.size})"),
                tr("Fallos detectados pero aún no confirmados:\n", "Faults detected but not yet confirmed:\n") + codes(d.pending))
        }
        if (d.stored.isEmpty() && d.pending.isEmpty() && d.permanent.isEmpty() && mon?.milOn != true) {
            f += Finding(Severity.OK, tr("Sin códigos de avería", "No fault codes"),
                tr("No hay códigos guardados, pendientes ni permanentes.", "No stored, pending or permanent codes."))
        }

        // --- Detector de borrado reciente
        val clearSigns = mutableListOf<String>()
        d.distSinceClearKm?.let {
            if (it < 200) clearSigns += tr("solo $it km desde el último borrado de códigos", "only $it km since codes were last cleared")
        }
        d.warmupsSinceClear?.let {
            if (it < 20) clearSigns += tr("solo $it ciclos de calentamiento desde el borrado", "only $it warm-up cycles since clearing")
        }
        d.minutesSinceClear?.let {
            if (it < 300) clearSigns += tr("solo $it min de motor desde el borrado", "only $it min of engine running since clearing")
        }
        val incomplete = mon?.incomplete.orEmpty()
        if (incomplete.size >= 2) {
            clearSigns += tr("${incomplete.size} monitores sin completar", "${incomplete.size} monitors not complete") +
                " (${incomplete.joinToString { it.name }})"
        }

        when {
            clearSigns.size >= 2 -> f += Finding(Severity.ALERTA, tr("Códigos borrados recientemente", "Codes recently cleared"),
                tr("Varias señales indican un borrado reciente, posible intento de ocultar averías:\n• ",
                    "Several signs point to a recent clear, possibly to hide faults:\n• ") +
                    clearSigns.joinToString("\n• ") +
                    tr("\nPide al vendedor que explique por qué y vuelve a mirar el coche tras unos días de uso.",
                        "\nAsk the seller why, and check the car again after a few days of use."))
            clearSigns.size == 1 -> f += Finding(Severity.AVISO, tr("Posible borrado reciente", "Possible recent clear"),
                clearSigns.first().replaceFirstChar { it.uppercase() } +
                    tr(". Puede ser normal tras desconectar la batería o un cambio de batería; pregunta.",
                        ". It can be normal after disconnecting or replacing the battery; ask."))
            incomplete.size == 1 -> f += Finding(Severity.AVISO, tr("1 monitor sin completar", "1 monitor not complete"),
                incomplete.first().name + tr(". Suele ser normal (sobre todo EVAP), pero conviene anotarlo.",
                    ". Usually normal (especially EVAP), but worth noting."))
            mon != null -> f += Finding(Severity.OK, tr("Sin señales de borrado reciente", "No signs of a recent clear"),
                tr("Monitores completados.", "Monitors complete."))
        }

        d.distWithMilKm?.let {
            if (it > 0) f += Finding(Severity.AVISO, tr("Kilómetros con el testigo encendido", "Distance with the check engine light on"),
                tr("Se han recorrido $it km con el testigo de avería encendido.", "$it km have been driven with the check engine light on."))
        }

        // --- Identidad
        if (d.vin == null) {
            f += Finding(Severity.AVISO, tr("La centralita no devuelve el VIN", "The ECU doesn't report the VIN"),
                tr("Habitual en coches anteriores a ~2008. Comprueba el VIN físicamente en el chasis, el parabrisas y los papeles.",
                    "Common on cars older than ~2008. Check the VIN physically on the chassis, windscreen and papers."))
        } else if (car.vinPlate.isNotBlank() && !car.vinPlate.trim().equals(d.vin, ignoreCase = true)) {
            f += Finding(Severity.ALERTA, tr("El VIN no coincide", "VIN mismatch"),
                tr("Centralita: ${d.vin} · Introducido: ${car.vinPlate.trim().uppercase()}. Centralita cambiada o documentación que no corresponde.",
                    "ECU: ${d.vin} · Entered: ${car.vinPlate.trim().uppercase()}. Replaced ECU or paperwork that doesn't match."))
        } else if (car.vinPlate.isNotBlank()) {
            f += Finding(Severity.OK, tr("VIN coincide", "VIN matches"), d.vin)
        }

        val dashKm = car.dashKm.filter { it.isDigit() }.toDoubleOrNull()
        val ecuKm = d.ecuOdometerKm
        if (dashKm != null && ecuKm != null) {
            val diff = abs(dashKm - ecuKm)
            if (diff > maxOf(500.0, dashKm * 0.03)) {
                f += Finding(Severity.ALERTA, tr("Kilometraje no coincide", "Odometer mismatch"),
                    tr("Cuadro: ${dashKm.toInt()} km · Centralita: ${ecuKm.toInt()} km. Posible cuentakilómetros manipulado.",
                        "Dashboard: ${dashKm.toInt()} km · ECU: ${ecuKm.toInt()} km. Possible odometer tampering."))
            } else {
                f += Finding(Severity.OK, tr("Kilometraje coherente", "Odometer consistent"),
                    tr("Cuadro y centralita coinciden.", "Dashboard and ECU match."))
            }
        } else if (ecuKm == null) {
            f += Finding(Severity.AVISO, tr("Kilometraje de centralita no disponible", "ECU odometer not available"),
                tr("Este coche no expone el odómetro por OBD2 estándar. Compara con el historial de mantenimiento y los registros.",
                    "This car doesn't report the odometer over standard OBD2. Compare with the service history and records."))
        }
    }

    private fun liveRules(samples: List<Sample>, f: MutableList<Finding>) {
        if (samples.isEmpty()) {
            f += Finding(Severity.AVISO, tr("Sin prueba en vivo", "No live test"),
                tr("No se ha grabado ninguna fase de la inspección.", "No inspection phase has been recorded."))
            return
        }

        // Motor precalentado
        val firstCoolant = samples.firstOrNull { it.values["coolant"] != null }?.values?.get("coolant")
        if (firstCoolant != null && firstCoolant > 50) {
            f += Finding(Severity.AVISO, tr("Motor ya caliente al empezar", "Engine already warm at start"),
                tr("Refrigerante a ${firstCoolant.toInt()} °C en la primera lectura. El vendedor pudo arrancarlo antes " +
                    "para ocultar ruidos o humos en frío. Si puedes, vuelve otro día y pide verlo en frío.",
                    "Coolant at ${firstCoolant.toInt()} °C on the first reading. The seller may have started it beforehand " +
                        "to hide cold-start noises or smoke. If possible, come back another day and ask to see it cold."))
        }

        // Batería en reposo
        samples.filter { it.phase == Phase.CONTACTO }.stat("voltage_bat")?.let {
            if (it.avg < 12.2) f += Finding(Severity.AVISO, tr("Batería débil", "Weak battery"),
                tr("Tensión en reposo de %.1f V (sana: 12,4-12,8 V).", "Resting voltage of %.1f V (healthy: 12.4-12.8 V).").format(it.avg))
        }

        // Carga con motor en marcha
        val running = samples.filter { (it.values["rpm"] ?: 0.0) > 500 }
        running.stat("voltage_bat")?.let {
            if (it.avg < 13.2) f += Finding(Severity.ALERTA, tr("Carga baja con el motor en marcha", "Low charging with engine running"),
                tr("Media de %.1f V (normal: 13,5-14,7 V). Revisar alternador.", "Average of %.1f V (normal: 13.5-14.7 V). Check the alternator.").format(it.avg))
            else if (it.max > 15.2) f += Finding(Severity.ALERTA, tr("Sobrecarga del alternador", "Alternator overcharging"),
                tr("Picos de %.1f V. Posible regulador defectuoso.", "Peaks of %.1f V. Possible faulty regulator.").format(it.max))
            else f += Finding(Severity.OK, tr("Sistema de carga correcto", "Charging system OK"),
                tr("Media de %.1f V en marcha.", "Average of %.1f V while running.").format(it.avg))
            Unit
        }

        // Temperatura
        running.stat("coolant")?.let {
            val runMinutes = (running.last().t - running.first().t) / 60000.0
            if (it.max > 108) f += Finding(Severity.ALERTA, tr("Temperatura alta", "High temperature"),
                tr("El refrigerante llegó a ${it.max.toInt()} °C. Posible problema de refrigeración o junta de culata.",
                    "Coolant reached ${it.max.toInt()} °C. Possible cooling system or head gasket problem."))
            else if (runMinutes > 15 && it.max < 70) f += Finding(Severity.AVISO, tr("El motor no llega a temperatura", "Engine doesn't warm up"),
                tr("Máximo ${it.max.toInt()} °C tras ${runMinutes.toInt()} min. Posible termostato abierto.",
                    "Maximum ${it.max.toInt()} °C after ${runMinutes.toInt()} min. Possible stuck-open thermostat."))
        }
        running.stat("oil")?.let {
            if (it.max > 130) f += Finding(Severity.ALERTA, tr("Aceite muy caliente", "Oil very hot"),
                tr("Máximo ${it.max.toInt()} °C.", "Maximum ${it.max.toInt()} °C."))
        }

        // Ralentí estable (descartando el primer minuto tras arrancar)
        val idle = samples.filter { it.phase == Phase.RALENTI && (it.values["speed"] ?: 0.0) < 1 && (it.values["rpm"] ?: 0.0) > 300 }
        if (idle.size > 20) {
            val start = idle.first().t + 60_000
            val rpms = idle.filter { it.t > start }.mapNotNull { it.values["rpm"] }
            if (rpms.size > 10) {
                val mean = rpms.average()
                val sd = sqrt(rpms.sumOf { (it - mean) * (it - mean) } / rpms.size)
                val cv = sd / mean
                if (cv > 0.08) f += Finding(Severity.AVISO, tr("Ralentí inestable", "Unstable idle"),
                    tr("RPM media %.0f con variación del %.0f %%. Posibles fallos de encendido, fugas de vacío o soportes.",
                        "Average %.0f RPM with %.0f %% variation. Possible misfires, vacuum leaks or engine mounts.").format(mean, cv * 100))
                else f += Finding(Severity.OK, tr("Ralentí estable", "Stable idle"),
                    tr("RPM media %.0f.", "Average %.0f RPM.").format(mean))
            }
        }

        // Ajustes de combustible (con motor caliente)
        val warm = running.filter { (it.values["coolant"] ?: 0.0) >= 70 }
        val stft = warm.stat("stft1")?.avg
        val ltft = warm.stat("ltft1")?.avg
        if (stft != null || ltft != null) {
            val total = (stft ?: 0.0) + (ltft ?: 0.0)
            when {
                abs(total) > 20 -> f += Finding(Severity.ALERTA, tr("Mezcla muy desajustada", "Fuel mixture far off"),
                    tr("Corrección total de %.1f %%. ", "Total correction of %.1f %%. ").format(total) +
                        if (total > 0) tr("Mezcla pobre: fugas de vacío, caudalímetro o inyección.", "Lean mixture: vacuum leaks, MAF or fuel delivery.")
                        else tr("Mezcla rica: inyectores, sonda o presión de combustible.", "Rich mixture: injectors, O2 sensor or fuel pressure."))
                abs(total) > 10 -> f += Finding(Severity.AVISO, tr("Mezcla algo desajustada", "Fuel mixture slightly off"),
                    tr("Corrección total de %.1f %%.", "Total correction of %.1f %%.").format(total))
                else -> f += Finding(Severity.OK, tr("Ajustes de combustible normales", "Fuel trims normal"),
                    tr("Corrección total de %.1f %%.", "Total correction of %.1f %%.").format(total))
            }
        }

        if (samples.none { it.phase == Phase.CARRETERA }) {
            f += Finding(Severity.AVISO, tr("Sin prueba en carretera", "No road test"),
                tr("Muchas averías (turbo, caja, temperatura) solo aparecen circulando.",
                    "Many faults (turbo, gearbox, temperature) only show up while driving."))
        }
    }
}
