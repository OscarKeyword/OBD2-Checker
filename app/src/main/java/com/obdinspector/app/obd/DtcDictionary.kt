package com.obdinspector.app.obd

import com.obdinspector.app.i18n.tr

/**
 * Descripciones de los códigos genéricos (SAE J2012) más habituales, en español e inglés.
 * Para el resto se da la familia del sistema afectado; la IA que lea el informe
 * puede completar el significado exacto para la marca y el modelo.
 */
object DtcDictionary {

    private val known: Map<String, Pair<String, String>> = mapOf(
        "P0010" to ("Actuador árbol de levas A (admisión) – circuito" to "Camshaft A actuator (intake) – circuit"),
        "P0011" to ("Árbol de levas A – distribución demasiado avanzada" to "Camshaft A – timing over-advanced"),
        "P0016" to ("Correlación cigüeñal / árbol de levas (posible distribución estirada)" to "Crankshaft / camshaft correlation (possible stretched timing chain)"),
        "P0087" to ("Presión del rail de combustible demasiado baja" to "Fuel rail pressure too low"),
        "P0088" to ("Presión del rail de combustible demasiado alta" to "Fuel rail pressure too high"),
        "P0101" to ("Caudalímetro (MAF) – rango / funcionamiento" to "Mass air flow (MAF) – range / performance"),
        "P0102" to ("Caudalímetro (MAF) – señal baja" to "Mass air flow (MAF) – low input"),
        "P0106" to ("Sensor de presión de admisión (MAP) – rango / funcionamiento" to "Manifold pressure (MAP) – range / performance"),
        "P0115" to ("Sensor de temperatura del refrigerante – circuito" to "Coolant temperature sensor – circuit"),
        "P0128" to ("Temperatura del refrigerante por debajo de la del termostato (termostato abierto)" to "Coolant below thermostat temperature (stuck-open thermostat)"),
        "P0130" to ("Sonda lambda (B1S1) – circuito" to "O2 sensor (B1S1) – circuit"),
        "P0171" to ("Mezcla demasiado pobre (banco 1) – posible fuga de vacío" to "System too lean (bank 1) – possible vacuum leak"),
        "P0172" to ("Mezcla demasiado rica (banco 1)" to "System too rich (bank 1)"),
        "P0174" to ("Mezcla demasiado pobre (banco 2)" to "System too lean (bank 2)"),
        "P0217" to ("Sobrecalentamiento del motor" to "Engine overheating"),
        "P0234" to ("Sobrepresión del turbo" to "Turbo overboost"),
        "P0299" to ("Turbo / compresor – presión insuficiente (underboost)" to "Turbo / supercharger underboost"),
        "P0300" to ("Fallos de encendido aleatorios / múltiples cilindros" to "Random / multiple cylinder misfire"),
        "P0301" to ("Fallo de encendido cilindro 1" to "Cylinder 1 misfire"),
        "P0302" to ("Fallo de encendido cilindro 2" to "Cylinder 2 misfire"),
        "P0303" to ("Fallo de encendido cilindro 3" to "Cylinder 3 misfire"),
        "P0304" to ("Fallo de encendido cilindro 4" to "Cylinder 4 misfire"),
        "P0305" to ("Fallo de encendido cilindro 5" to "Cylinder 5 misfire"),
        "P0306" to ("Fallo de encendido cilindro 6" to "Cylinder 6 misfire"),
        "P0325" to ("Sensor de detonación – circuito" to "Knock sensor – circuit"),
        "P0335" to ("Sensor de posición del cigüeñal – circuito" to "Crankshaft position sensor – circuit"),
        "P0340" to ("Sensor de posición del árbol de levas – circuito" to "Camshaft position sensor – circuit"),
        "P0380" to ("Calentadores (diésel) – circuito" to "Glow plugs (diesel) – circuit"),
        "P0401" to ("EGR – caudal insuficiente" to "EGR – insufficient flow"),
        "P0402" to ("EGR – caudal excesivo" to "EGR – excessive flow"),
        "P0420" to ("Eficiencia del catalizador por debajo del umbral (banco 1)" to "Catalyst efficiency below threshold (bank 1)"),
        "P0430" to ("Eficiencia del catalizador por debajo del umbral (banco 2)" to "Catalyst efficiency below threshold (bank 2)"),
        "P0440" to ("Sistema EVAP – fallo" to "EVAP system – malfunction"),
        "P0442" to ("Sistema EVAP – fuga pequeña" to "EVAP system – small leak"),
        "P0455" to ("Sistema EVAP – fuga grande (tapón de combustible)" to "EVAP system – large leak (fuel cap)"),
        "P0456" to ("Sistema EVAP – fuga muy pequeña" to "EVAP system – very small leak"),
        "P0500" to ("Sensor de velocidad del vehículo" to "Vehicle speed sensor"),
        "P0505" to ("Control de ralentí – sistema" to "Idle control system"),
        "P0507" to ("Ralentí más alto de lo esperado" to "Idle speed higher than expected"),
        "P0562" to ("Tensión del sistema baja (batería / alternador)" to "System voltage low (battery / alternator)"),
        "P0563" to ("Tensión del sistema alta" to "System voltage high"),
        "P0571" to ("Interruptor de freno – circuito" to "Brake switch – circuit"),
        "P0600" to ("Fallo de comunicación de la centralita" to "ECU communication fault"),
        "P0606" to ("Procesador de la centralita – fallo" to "ECU processor fault"),
        "P0700" to ("Fallo en el sistema de control de la transmisión (mirar centralita de la caja)" to "Transmission control system fault (check transmission ECU)"),
        "P0715" to ("Sensor de velocidad de entrada de la caja – circuito" to "Transmission input speed sensor – circuit"),
        "P0730" to ("Relación de marcha incorrecta (caja de cambios)" to "Incorrect gear ratio (transmission)"),
        "P0741" to ("Embrague del convertidor de par – rendimiento" to "Torque converter clutch – performance"),
        "P2002" to ("Filtro de partículas (DPF) – eficiencia por debajo del umbral" to "Particulate filter (DPF) – efficiency below threshold"),
        "P2463" to ("Filtro de partículas (DPF) – acumulación de hollín" to "Particulate filter (DPF) – soot accumulation"),
        "P242F" to ("Filtro de partículas (DPF) – restricción por ceniza" to "Particulate filter (DPF) – ash restriction"),
        "U0100" to ("Pérdida de comunicación con la centralita del motor" to "Lost communication with engine ECU"),
        "U0101" to ("Pérdida de comunicación con la centralita de la caja de cambios" to "Lost communication with transmission ECU"),
        "U0121" to ("Pérdida de comunicación con el módulo ABS" to "Lost communication with ABS module"),
    )

    fun describe(code: String): String {
        known[code]?.let { return tr(it.first, it.second) }
        if (code.length < 5) return tr("Código desconocido", "Unknown code")
        val generic = code[1] == '0' || code[1] == '2'
        val prefix = if (generic) "" else tr("Específico del fabricante – ", "Manufacturer specific – ")
        val family = when (code[0]) {
            'P' -> when (code[2]) {
                '0', '1', '2' -> tr("medición de aire y combustible", "fuel and air metering")
                '3' -> tr("encendido / fallos de encendido", "ignition / misfire")
                '4' -> tr("control de emisiones", "emission controls")
                '5' -> tr("velocidad, ralentí y entradas auxiliares", "speed, idle and auxiliary inputs")
                '6' -> tr("centralita y salidas", "computer and output circuits")
                '7', '8', '9' -> tr("transmisión", "transmission")
                else -> tr("motor / transmisión", "engine / transmission")
            }
            'C' -> tr("chasis (ABS, dirección, suspensión)", "chassis (ABS, steering, suspension)")
            'B' -> tr("carrocería (airbag, confort, climatización)", "body (airbag, comfort, climate)")
            'U' -> tr("red de comunicaciones entre módulos", "module communication network")
            else -> tr("sistema desconocido", "unknown system")
        }
        return prefix + family.replaceFirstChar { it.uppercase() }
    }
}
