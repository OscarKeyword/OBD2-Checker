package com.obdinspector.app.ui

import com.obdinspector.app.i18n.AppLanguage
import com.obdinspector.app.i18n.Lang

/** Explicación de cada dato del panel para alguien que no sabe de coches. */
data class PidHelp(val what: String, val normal: String, val worry: String)

object PidHelpTexts {

    /** Textos en el idioma activo. */
    val texts: Map<String, PidHelp> get() = if (AppLanguage.current == Lang.EN) en else es

    private val es: Map<String, PidHelp> = mapOf(
        "rpm" to PidHelp(
            what = "Las vueltas que da el motor cada minuto. Es lo mismo que marca la aguja del cuentarrevoluciones en el cuadro.",
            normal = "Con el coche parado y el motor caliente, entre 650 y 950 rpm. Recién arrancado en frío puede estar algo más alto (hasta unas 1.200) durante uno o dos minutos.",
            worry = "Si con el coche parado sube y baja solo, el motor tiembla o se nota que \"se quiere calar\".",
        ),
        "speed" to PidHelp(
            what = "La velocidad del coche según los sensores de las ruedas.",
            normal = "Debería parecerse a la del velocímetro. Es normal que el velocímetro marque un poco más (unos 3-5 km/h a 100).",
            worry = "Si la diferencia es grande puede haber un sensor de velocidad estropeado o ruedas de otra medida.",
        ),
        "coolant" to PidHelp(
            what = "La temperatura del líquido que enfría el motor. Es el mejor indicador de si el motor está frío o caliente.",
            normal = "Al llegar a ver el coche debería estar a temperatura ambiente (motor frío). En marcha, una vez caliente, entre 85 y 105 °C.",
            worry = "Si ya está caliente al llegar (el vendedor lo pudo arrancar antes para ocultar algo), si pasa de 105-110 °C, o si tras 15 minutos conduciendo no llega a 70 °C.",
        ),
        "oil" to PidHelp(
            what = "La temperatura del aceite del motor. Tarda más en calentarse que el líquido refrigerante.",
            normal = "Entre 90 y 120 °C conduciendo con normalidad. Por debajo de 70-80 °C es mejor no acelerar a fondo.",
            worry = "Si supera los 130 °C. Muchos coches no dan este dato y no aparecerá.",
        ),
        "boost" to PidHelp(
            what = "Cuánto aire extra está metiendo el turbo en el motor, por encima de la presión normal del aire. Solo tiene sentido en coches con turbo.",
            normal = "Parado o en llano, cerca de 0 o negativo. Acelerando a fondo, un coche con turbo suele llegar a entre 0,6 y 1,5 bar según el modelo. En un coche sin turbo siempre estará en 0 o por debajo.",
            worry = "Si en un coche con turbo no sube al acelerar fuerte (turbo gastado o fuga de aire), o si el coche va sin fuerza.",
        ),
        "map" to PidHelp(
            what = "La presión del aire dentro del conducto por el que respira el motor. La app la usa para calcular la del turbo.",
            normal = "Con el motor apagado, unos 100 kPa (la presión del aire de la calle). Al ralentí, en un gasolina sin turbo, entre 25 y 40 kPa. Acelerando, en un turbo, por encima de 100.",
            worry = "Este dato solo, sin más, no indica avería. Fíjate mejor en el dato del turbo.",
        ),
        "load" to PidHelp(
            what = "Qué parte de su fuerza máxima está usando el motor en este momento.",
            normal = "Parado al ralentí, entre 15 y 35 %. Circulando tranquilo, 20-50 %. Acelerando a fondo, cerca del 100 %.",
            worry = "Si al ralentí con todo apagado (aire acondicionado, luces) está muy alta: algo está \"frenando\" al motor.",
        ),
        "throttle" to PidHelp(
            what = "Cuánto está abierto el paso de aire al motor, que depende de cuánto pisas el acelerador.",
            normal = "Sin pisar el pedal, un valor bajo (no siempre es 0 %). Pisando a fondo, un valor alto.",
            worry = "Si se mueve solo sin tocar el pedal o no sube al pisar a fondo.",
        ),
        "iat" to PidHelp(
            what = "La temperatura del aire que entra en el motor.",
            normal = "Parecida a la de la calle, unos grados más con el coche parado. En coches con turbo sube al acelerar y debería bajar rápido después.",
            worry = "Si en un coche con turbo se dispara mucho por encima de la temperatura de la calle al acelerar: el enfriador del turbo (intercooler) puede no funcionar bien.",
        ),
        "stft1" to PidHelp(
            what = "Corrección que la centralita aplica en cada momento para mantener la proporción correcta de aire y combustible. Positivo: añade combustible. Negativo: lo quita. B1 = banco 1 del motor.",
            normal = "Cerca del 0 %. Aceptable entre −10 % y +10 %. Es normal que varíe continuamente.",
            worry = "+15 % o más: mezcla pobre (sobra aire o falta combustible). Causas habituales: fugas de vacío, caudalímetro (MAF) o baja presión de combustible.\n" +
                "−15 % o menos: mezcla rica (sobra combustible). Causas habituales: inyectores que gotean, filtro de aire obstruido o sonda lambda defectuosa.",
        ),
        "ltft1" to PidHelp(
            what = "Corrección de combustible que la centralita ha aprendido con el tiempo y aplica de forma permanente. Indica si el motor arrastra un desajuste continuado. B1 = banco 1 del motor.",
            normal = "Entre −5 % y +5 %.",
            worry = "Más de +10 %: falta combustible o entra aire de más (fugas, sensores). Menos de −10 %: sobra combustible (inyectores, sensores). Mídelo con el motor caliente.",
        ),
        "voltage_bat" to PidHelp(
            what = "La tensión de la batería, medida por el propio adaptador.",
            normal = "Con el motor apagado, entre 12,4 y 12,8 V. Con el motor encendido, entre 13,5 y 14,7 V: es la señal de que el alternador está cargando la batería.",
            worry = "Motor apagado por debajo de 12,2 V: batería débil. Motor encendido por debajo de 13,2 V: el alternador no carga bien. Por encima de 15 V: sobrecarga, que puede dañar la batería.",
        ),
        "voltage_ecu" to PidHelp(
            what = "La misma tensión de la batería, pero medida por el ordenador del coche (la centralita).",
            normal = "Debería ser muy parecida a la de \"Batería\".",
            worry = "Mismos límites que la batería. Si las dos medidas difieren mucho, puede haber un mal contacto o un cable en mal estado.",
        ),
    )

    private val en: Map<String, PidHelp> = mapOf(
        "rpm" to PidHelp(
            what = "How many turns the engine makes per minute. It's the same as the rev counter needle on the dashboard.",
            normal = "With the car stopped and the engine warm, between 650 and 950 rpm. Just after a cold start it can be a bit higher (up to about 1,200) for a minute or two.",
            worry = "If it rises and falls on its own with the car stopped, the engine shakes, or it feels like it's about to stall.",
        ),
        "speed" to PidHelp(
            what = "The car's speed according to the wheel sensors.",
            normal = "It should be close to the speedometer. It's normal for the speedometer to read a little higher (about 3-5 km/h at 100).",
            worry = "A large difference may mean a faulty speed sensor or wheels of a different size.",
        ),
        "coolant" to PidHelp(
            what = "The temperature of the liquid that cools the engine. It's the best indicator of whether the engine is cold or warm.",
            normal = "When you arrive to see the car it should be at ambient temperature (cold engine). Once warm and running, between 85 and 105 °C.",
            worry = "If it's already warm when you arrive (the seller may have started it to hide something), if it goes above 105-110 °C, or if it doesn't reach 70 °C after 15 minutes of driving.",
        ),
        "oil" to PidHelp(
            what = "The engine oil temperature. It takes longer to warm up than the coolant.",
            normal = "Between 90 and 120 °C in normal driving. Below 70-80 °C it's best not to accelerate hard.",
            worry = "If it goes above 130 °C. Many cars don't report this value and it won't appear.",
        ),
        "boost" to PidHelp(
            what = "How much extra air the turbo is pushing into the engine, above normal air pressure. Only relevant for turbocharged cars.",
            normal = "Stopped or cruising on flat ground, close to 0 or negative. Under full throttle, a turbo car usually reaches 0.6 to 1.5 bar depending on the model. A non-turbo car will always read 0 or below.",
            worry = "If it doesn't rise under hard acceleration on a turbo car (worn turbo or air leak), or if the car feels down on power.",
        ),
        "map" to PidHelp(
            what = "The air pressure inside the duct the engine breathes through. The app uses it to calculate turbo boost.",
            normal = "With the engine off, about 100 kPa (outside air pressure). At idle, on a non-turbo petrol engine, between 25 and 40 kPa. Under acceleration on a turbo car, above 100.",
            worry = "This value alone doesn't indicate a fault. Look at the boost value instead.",
        ),
        "load" to PidHelp(
            what = "How much of its maximum power the engine is using right now.",
            normal = "At idle, between 15 and 35 %. Cruising gently, 20-50 %. Under full throttle, close to 100 %.",
            worry = "If it's very high at idle with everything switched off (air conditioning, lights): something is holding the engine back.",
        ),
        "throttle" to PidHelp(
            what = "How far the air intake to the engine is open, which depends on how much you press the accelerator.",
            normal = "With your foot off the pedal, a low value (not always 0 %). With the pedal fully pressed, a high value.",
            worry = "If it moves on its own without touching the pedal or doesn't rise when you floor it.",
        ),
        "iat" to PidHelp(
            what = "The temperature of the air entering the engine.",
            normal = "Similar to the outside temperature, a few degrees higher with the car stopped. On turbo cars it rises under acceleration and should drop quickly afterwards.",
            worry = "If on a turbo car it shoots well above the outside temperature under acceleration: the turbo cooler (intercooler) may not be working properly.",
        ),
        "stft1" to PidHelp(
            what = "Correction the ECU applies at every moment to keep the right ratio of air and fuel. Positive: it's adding fuel. Negative: it's removing fuel. B1 = engine bank 1.",
            normal = "Close to 0 %. Acceptable between −10 % and +10 %. It's normal for it to change constantly.",
            worry = "+15 % or more: lean mixture (too much air or not enough fuel). Common causes: vacuum leaks, mass air flow sensor (MAF) or low fuel pressure.\n" +
                "−15 % or less: rich mixture (too much fuel). Common causes: leaking injectors, clogged air filter or faulty oxygen sensor.",
        ),
        "ltft1" to PidHelp(
            what = "Fuel correction the ECU has learned over time and applies permanently. It shows whether the engine has an ongoing imbalance. B1 = engine bank 1.",
            normal = "Between −5 % and +5 %.",
            worry = "Above +10 %: not enough fuel or extra air getting in (leaks, sensors). Below −10 %: too much fuel (injectors, sensors). Check it with the engine warm.",
        ),
        "voltage_bat" to PidHelp(
            what = "The battery voltage, measured by the adapter itself.",
            normal = "With the engine off, between 12.4 and 12.8 V. With the engine running, between 13.5 and 14.7 V: this shows the alternator is charging the battery.",
            worry = "Engine off below 12.2 V: weak battery. Engine running below 13.2 V: the alternator isn't charging properly. Above 15 V: overcharging, which can damage the battery.",
        ),
        "voltage_ecu" to PidHelp(
            what = "The same battery voltage, but measured by the car's computer (the ECU).",
            normal = "It should be very close to the \"Battery\" value.",
            worry = "Same limits as the battery. If the two readings differ a lot, there may be a poor connection or a damaged wire.",
        ),
    )
}
