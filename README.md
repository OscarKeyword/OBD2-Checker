# OBD Inspector

App Android gratuita que convierte cualquier móvil Android (también uno viejo que ya no uses) en un **panel OBD2 en vivo** y una **herramienta de inspección antes de comprar un coche usado**. Genera un informe que puedes exportar y analizar con cualquier asistente de IA.

Solo necesitas un adaptador ELM327, que es barato y fácil de encontrar, y esta app.

## Qué necesitas

- Un móvil **Android 6.0 o superior** con Bluetooth.
- Un adaptador **ELM327**, de cualquiera de estos dos tipos (la app detecta cuál es y se conecta como corresponde):
  - **Bluetooth LE (BLE / Bluetooth 4.0)**: no hace falta emparejarlo.
  - **Bluetooth clásico (Bluetooth 2.0 / 3.0)**: hay que emparejarlo antes en los ajustes del móvil.
- Un coche con conector **OBD2**. En general, los de gasolina desde ~2001 en Europa, ~1996 en EE. UU. y ~2006 en Australia, y los diésel unos años después.

## Qué hace

| Pestaña | Función |
|---|---|
| **Panel** | RPM, velocidad, temperatura del refrigerante y del aceite, turbo (presión de admisión menos la atmosférica), carga, acelerador, ajustes de combustible y tensión. Solo muestra los datos que el coche ofrece. |
| **Diagnóstico** | Códigos de avería guardados, pendientes y permanentes; testigo de avería; monitores de preparación; km, arranques y minutos desde el último borrado de códigos; VIN y odómetro de la centralita si el coche los da. **La app nunca borra códigos.** |
| **Inspección** | Prueba guiada en 3 fases (contacto, ralentí en frío y carretera) que guarda los datos de cada una. |
| **Informe** | Datos del coche, conclusiones automáticas (ALERTA / AVISO / OK) y un botón para exportar **PDF + TXT** y enviarlos por correo. El TXT incluye instrucciones para la IA y los datos en bruto en JSON: basta con pegarlo en tu asistente de IA preferido. |
| **Ajustes** (engranaje, arriba a la derecha) | Estado de la conexión y botón **Desconectar**. Idioma (español o inglés): se aplica al instante al pulsar Guardar, con o sin el adaptador conectado, y también a los informes que exportes después. |

### Avisos automáticos (funcionan sin internet)

- Borrado reciente de códigos: pocos km, arranques o minutos desde el borrado, o varios monitores sin completar.
- Testigo de avería encendido y códigos guardados, pendientes o permanentes.
- VIN de la centralita distinto del que has introducido.
- Km de la centralita distintos de los del cuadro (solo en coches que dan ese dato, el PID A6).
- Motor ya caliente al llegar, señal de que lo arrancaron antes de tu visita.
- Batería débil, o alternador que carga poco o demasiado.
- Sobrecalentamiento o termostato abierto.
- Ralentí inestable.
- Ajustes de combustible fuera de rango, que pueden indicar fugas de vacío o problemas de inyección.

## Cómo instalarla

1. Instala **Android Studio** (gratis) en tu ordenador y abre esta carpeta. La primera vez, deja que termine de sincronizar: descarga Gradle y las dependencias.
2. En el móvil, activa las **opciones de desarrollador**: *Ajustes → Información del teléfono →* toca 7 veces *Número de compilación* (en algunas marcas se llama *Versión de MIUI*, *Versión de software* o parecido). Después, en *Opciones de desarrollador*, activa **Depuración USB**. Algunas marcas piden además activar *Instalar vía USB*, iniciar sesión con la cuenta del fabricante o tener una SIM puesta.
3. Conecta el móvil por USB y pulsa ▶ *Run* en Android Studio.
4. Enchufa el adaptador en el conector OBD del coche (normalmente está bajo el volante) y pon el contacto.
   - **BLE**: **no lo emparejes en Ajustes**. Abre la app, pulsa **Conectar** y aparecerá en "Cerca (BLE)". En Android 11 o anterior, la ubicación del móvil tiene que estar activada para buscar.
   - **Bluetooth clásico**: emparéjalo antes en *Ajustes → Bluetooth* (el PIN suele ser 1234 o 0000) y aparecerá en "Emparejados".
5. Toca el adaptador en la lista. La barra de arriba indicará el tipo de conexión (BLE o Bluetooth) y el protocolo del coche.

### Modo dispositivo dedicado

Si vas a dejar el móvil solo para esto, la app puede funcionar como **pantalla de inicio**: pulsa el botón de inicio, elige *OBD Inspector → Siempre*, y el móvil arrancará directamente en el panel. La pantalla no se apaga mientras la app está abierta. Para volver a la pantalla de inicio normal: *Ajustes → Aplicaciones → Aplicaciones predeterminadas → Pantalla de inicio*.

## Limitaciones

- La temperatura del aceite y el odómetro de la centralita no son datos estándar en muchos coches. Si el coche no los da, no aparecen.
- Algunos coches antiguos o importados pueden no tener OBD2 estándar.
- Solo lee la centralita del motor (estándar OBD2). La caja de cambios, el ABS y los airbags usan protocolos propios de cada marca.
- El OBD no ve óxido, golpes, el chasis ni el estado mecánico de la caja o la suspensión. Haz siempre una revisión visual y, si puedes, una inspección en un taller. Comprueba también en el registro oficial de tu país, con el VIN, si el coche tiene deudas, es robado o ha sido declarado siniestro (en Australia, el **PPSR**).

## Estructura del código

```
bt/ElmConnection.kt        Protocolo ELM327 común (inicialización, comandos AT)
bt/BleElmConnection.kt     Conexión BLE (GATT) con detección automática del servicio
bt/ClassicElmConnection.kt Conexión Bluetooth clásico (SPP)
obd/ObdParser.kt           Decodificación: PIDs, DTC, VIN, monitores (incl. respuestas CAN multitrama)
obd/Pids.kt                Fórmulas SAE J1979 de los datos en vivo
obd/DtcDictionary.kt       Descripción de los códigos de avería habituales
i18n/Language.kt           Idioma activo (español / inglés) y función tr()
inspection/Rules.kt        Motor de reglas sin conexión
report/ReportBuilder.kt    PDF + TXT/JSON y envío por correo
ui/                        Pantallas en Jetpack Compose
```

## Ideas para próximas versiones

- Fallos de encendido por cilindro (modo 06).
- PIDs específicos de cada marca (temperatura del aceite, odómetro, regeneraciones del DPF).
- Gráficas en vivo y grabación de la prueba en carretera.
- Historial de coches inspeccionados para compararlos.

## Aviso

Esta app es una ayuda para revisar un coche, no un diagnóstico profesional. Úsala bajo tu responsabilidad y no manipules el móvil mientras conduces.
