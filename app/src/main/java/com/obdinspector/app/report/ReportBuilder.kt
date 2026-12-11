package com.obdinspector.app.report

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.obdinspector.app.inspection.CarInfo
import com.obdinspector.app.inspection.DiagnosticResult
import com.obdinspector.app.inspection.Finding
import com.obdinspector.app.inspection.Phase
import com.obdinspector.app.inspection.Sample
import com.obdinspector.app.inspection.stat
import com.obdinspector.app.i18n.tr
import com.obdinspector.app.obd.DtcDictionary
import com.obdinspector.app.obd.Pids
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Genera el informe en dos archivos:
 *  - PDF legible para personas (mecánico, vendedor).
 *  - TXT con instrucciones para una IA + resumen + datos en bruto en JSON.
 * Y lo comparte con el menú estándar de Android (Gmail, Outlook, WhatsApp…), sin servidores ni APIs de pago.
 */
object ReportBuilder {

    private val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
    private val fileFmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault())

    private const val AI_PROMPT_ES = """INSTRUCCIONES PARA LA IA
Eres un mecánico experto en diagnosis y en detección de fraudes en la compra de coches de segunda mano.
A continuación tienes un informe OBD2 de un coche usado que estoy valorando comprar en Australia.
1. Analiza los códigos de avería, el estado de los monitores de preparación y los datos en vivo.
2. Indica cualquier señal de fraude: códigos borrados recientemente, motor calentado antes de la visita,
   kilometraje o VIN que no cuadran.
3. Teniendo en cuenta la marca, el modelo y el año, relaciona los datos con averías conocidas de ese modelo.
4. Estima la gravedad y el coste aproximado de reparar cada problema.
5. Dame una lista de preguntas concretas para el vendedor y de comprobaciones físicas que debería hacer.
6. Termina con una recomendación clara: comprar, negociar el precio (indica cuánto) o descartar.
Ten en cuenta que no todos los coches exponen todos los datos por OBD2; si falta algo, dime cómo comprobarlo."""

    private const val AI_PROMPT_EN = """INSTRUCTIONS FOR THE AI
You are an expert mechanic specialised in diagnostics and in detecting fraud when buying used cars.
Below is an OBD2 report of a used car I'm considering buying in Australia.
1. Analyse the fault codes, the readiness monitor status and the live data.
2. Point out any sign of fraud: recently cleared codes, engine warmed up before the viewing,
   odometer or VIN that don't match.
3. Taking the make, model and year into account, relate the data to known faults of that model.
4. Estimate the severity and approximate repair cost of each problem.
5. Give me a list of specific questions for the seller and physical checks I should do.
6. Finish with a clear recommendation: buy, negotiate the price (say by how much) or walk away.
Bear in mind that not every car reports all data over OBD2; if something is missing, tell me how to check it."""

    fun humanText(car: CarInfo, diag: DiagnosticResult?, samples: List<Sample>, findings: List<Finding>): String = buildString {
        val na = tr("no disponible", "not available")
        appendLine(tr("INFORME DE INSPECCIÓN OBD2", "OBD2 INSPECTION REPORT"))
        appendLine(tr("Generado: ", "Generated: ") + dateFmt.format(Date()))
        appendLine()
        appendLine(tr("== VEHÍCULO ==", "== VEHICLE =="))
        appendLine(tr("Marca y modelo: ", "Make and model: ") + car.makeModel.ifBlank { "-" })
        appendLine(tr("Año: ", "Year: ") + car.year.ifBlank { "-" })
        appendLine(tr("Matrícula (rego): ", "Rego / plate: ") + car.plate.ifBlank { "-" })
        appendLine(tr("VIN en chasis/papeles: ", "VIN on chassis/papers: ") + car.vinPlate.ifBlank { "-" })
        appendLine(tr("VIN leído de la centralita: ", "VIN read from ECU: ") + (diag?.vin ?: na))
        appendLine(tr("Km en el cuadro: ", "Dashboard odometer (km): ") + car.dashKm.ifBlank { "-" })
        appendLine(tr("Km en la centralita: ", "ECU odometer (km): ") + (diag?.ecuOdometerKm?.let { "%.0f".format(it) } ?: na))
        appendLine(tr("Precio pedido: ", "Asking price: ") + (if (car.price.isBlank()) "-" else car.currency.format(car.price)))
        appendLine(tr("Lugar: ", "Location: ") + car.location.ifBlank { "-" })
        if (car.notes.isNotBlank()) appendLine(tr("Notas: ", "Notes: ") + car.notes)
        appendLine()

        appendLine(tr("== CONCLUSIONES AUTOMÁTICAS ==", "== AUTOMATIC FINDINGS =="))
        findings.forEach { f ->
            appendLine("[${f.severity.label}] ${f.title}")
            f.detail.lines().forEach { appendLine("    $it") }
        }
        appendLine()

        appendLine(tr("== DIAGNÓSTICO ==", "== DIAGNOSTICS =="))
        if (diag == null) {
            appendLine(tr("No realizado.", "Not run."))
        } else {
            appendLine(tr("Protocolo OBD: ", "OBD protocol: ") + diag.protocol)
            diag.monitors?.let { m ->
                appendLine(
                    tr("Testigo de avería (MIL): ", "Check engine light (MIL): ") +
                        (if (m.milOn) tr("ENCENDIDO", "ON") else tr("apagado", "off")) +
                        "  ·  " + tr("Códigos declarados: ", "Reported codes: ") + m.dtcCount +
                        "  ·  " + tr("Motor: ", "Engine: ") + (if (m.diesel) tr("diésel", "diesel") else tr("gasolina", "petrol")),
                )
                appendLine(tr("Monitores de preparación:", "Readiness monitors:"))
                m.monitors.forEach {
                    appendLine("    " + (if (it.complete) "[OK]" else tr("[NO COMPLETADO]", "[NOT COMPLETE]")) + " " + it.name)
                }
            }
            fun codes(title: String, list: List<String>) {
                appendLine("$title: " + if (list.isEmpty()) tr("ninguno", "none") else "")
                list.forEach { appendLine("    $it – ${DtcDictionary.describe(it)}") }
            }
            codes(tr("Códigos guardados", "Stored codes"), diag.stored)
            codes(tr("Códigos pendientes", "Pending codes"), diag.pending)
            codes(tr("Códigos permanentes", "Permanent codes"), diag.permanent)
            val nd = tr("n/d", "n/a")
            appendLine(tr("Km desde el último borrado: ", "Km since codes last cleared: ") + (diag.distSinceClearKm ?: nd))
            appendLine(tr("Ciclos de calentamiento desde el borrado: ", "Warm-up cycles since clearing: ") + (diag.warmupsSinceClear ?: nd))
            appendLine(tr("Minutos de motor desde el borrado: ", "Engine minutes since clearing: ") + (diag.minutesSinceClear ?: nd))
            appendLine(tr("Km con el testigo encendido: ", "Km with check engine light on: ") + (diag.distWithMilKm ?: nd))
            appendLine(tr("Minutos con el testigo encendido: ", "Minutes with check engine light on: ") + (diag.minutesWithMil ?: nd))
        }
        appendLine()

        appendLine(tr("== PRUEBA EN VIVO (mín / media / máx) ==", "== LIVE TEST (min / avg / max) =="))
        if (samples.isEmpty()) appendLine(tr("No realizada.", "Not done."))
        Phase.entries.forEach { ph ->
            val s = samples.filter { it.phase == ph }
            if (s.isEmpty()) return@forEach
            val minutes = (s.last().t - s.first().t) / 60000.0
            appendLine(ph.title + tr(" – %.1f min, %d lecturas", " – %.1f min, %d readings").format(minutes, s.size))
            Pids.dashboardOrder.forEach { key ->
                val st = s.stat(key) ?: return@forEach
                val m = Pids.meta[key] ?: return@forEach
                val fmt = "%.${m.decimals}f"
                appendLine("    ${m.label}: ${fmt.format(st.min)} / ${fmt.format(st.avg)} / ${fmt.format(st.max)} ${m.unit}")
            }
        }
    }

    fun json(car: CarInfo, diag: DiagnosticResult?, samples: List<Sample>, findings: List<Finding>): JSONObject {
        val root = JSONObject()
        root.put("generated", dateFmt.format(Date()))
        root.put("car", JSONObject().apply {
            put("make_model", car.makeModel); put("year", car.year); put("plate", car.plate)
            put("vin_plate", car.vinPlate); put("dash_km", car.dashKm); put("price", car.price); put("currency", car.currency.code)
            put("location", car.location); put("notes", car.notes)
        })
        diag?.let { d ->
            root.put("diagnostic", JSONObject().apply {
                put("protocol", d.protocol)
                put("vin_ecu", d.vin ?: JSONObject.NULL)
                put("mil_on", d.monitors?.milOn ?: JSONObject.NULL)
                put("engine", d.monitors?.let { if (it.diesel) "diesel" else "petrol" } ?: JSONObject.NULL)
                put("monitors", JSONArray().apply {
                    d.monitors?.monitors?.forEach { put(JSONObject().put("name", it.name).put("complete", it.complete)) }
                })
                put("dtc_stored", JSONArray(d.stored))
                put("dtc_pending", JSONArray(d.pending))
                put("dtc_permanent", JSONArray(d.permanent))
                put("km_since_codes_cleared", d.distSinceClearKm ?: JSONObject.NULL)
                put("warmups_since_codes_cleared", d.warmupsSinceClear ?: JSONObject.NULL)
                put("minutes_since_codes_cleared", d.minutesSinceClear ?: JSONObject.NULL)
                put("km_with_mil_on", d.distWithMilKm ?: JSONObject.NULL)
                put("minutes_with_mil_on", d.minutesWithMil ?: JSONObject.NULL)
                put("ecu_odometer_km", d.ecuOdometerKm ?: JSONObject.NULL)
                put("supported_pids", JSONArray(d.supportedPids.sorted().map { "%02X".format(it) }))
            })
        }
        root.put("findings", JSONArray().apply {
            findings.forEach { put(JSONObject().put("severity", it.severity.name).put("title", it.title).put("detail", it.detail)) }
        })
        // Serie temporal reducida (1 lectura cada ~5 s) para no hacer el archivo enorme
        root.put("samples", JSONArray().apply {
            var lastT = 0L
            val t0 = samples.firstOrNull()?.t ?: 0L
            samples.forEach { s ->
                if (s.t - lastT < 5000) return@forEach
                lastT = s.t
                val o = JSONObject().put("t_s", (s.t - t0) / 1000).put("phase", s.phase.name)
                s.values.forEach { (k, v) -> o.put(k, Math.round(v * 100) / 100.0) }
                put(o)
            }
        })
        return root
    }

    /** Crea los dos archivos y devuelve sus URIs compartibles. */
    fun buildFiles(context: Context, car: CarInfo, diag: DiagnosticResult?, samples: List<Sample>, findings: List<Finding>): List<Uri> {
        val dir = File(context.cacheDir, "reports").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val base = tr("inspeccion_", "inspection_") + car.plate.ifBlank { tr("coche", "car") }.filter { it.isLetterOrDigit() } +
            "_" + fileFmt.format(Date())
        val human = humanText(car, diag, samples, findings)

        val txt = File(dir, "$base.txt")
        txt.writeText(
            tr(AI_PROMPT_ES, AI_PROMPT_EN) + "\n\n" + human + "\n\n" + tr("== DATOS EN BRUTO (JSON) ==", "== RAW DATA (JSON) ==") + "\n" +
                json(car, diag, samples, findings).toString(2)
        )

        val pdf = File(dir, "$base.pdf")
        writePdf(pdf, human)

        val auth = context.packageName + ".fileprovider"
        return listOf(pdf, txt).map { FileProvider.getUriForFile(context, auth, it) }
    }

    private fun writePdf(file: File, text: String) {
        val doc = PdfDocument()
        val pageW = 595; val pageH = 842; val margin = 40f
        val paint = Paint().apply { textSize = 9.5f; typeface = Typeface.MONOSPACE; isAntiAlias = true }
        val bold = Paint(paint).apply { typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); textSize = 11f }
        val lineH = 13f
        val maxW = pageW - 2 * margin

        // Ajuste de líneas al ancho de página
        val lines = mutableListOf<String>()
        text.lines().forEach { raw ->
            var rest = raw
            if (rest.isEmpty()) lines += ""
            while (rest.isNotEmpty()) {
                val n = paint.breakText(rest, true, maxW, null).coerceAtLeast(1)
                lines += rest.substring(0, n)
                rest = if (n < rest.length) "      " + rest.substring(n) else ""
            }
        }

        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        var y = margin
        for (l in lines) {
            if (y > pageH - margin) {
                doc.finishPage(page)
                pageNo++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
                y = margin
            }
            val p = if (l.startsWith("==") || l.startsWith("INFORME") || l.startsWith("OBD2 INSPECTION")) bold else paint
            page.canvas.drawText(l, margin, y, p)
            y += lineH
        }
        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
    }

    fun share(context: Context, uris: List<Uri>, car: CarInfo) {
        val subject = (tr("Informe OBD2 – ", "OBD2 report – ") + car.makeModel.ifBlank { tr("coche", "car") } + " " + car.plate).trim()
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(
                Intent.EXTRA_TEXT,
                tr(
                    "Adjunto el informe de inspección OBD2.\n\nPara analizarlo con IA: abre el archivo .txt, " +
                        "copia todo su contenido y pégalo en ChatGPT, Claude o similar. Ya incluye las instrucciones.",
                    "Attached is the OBD2 inspection report.\n\nTo analyse it with AI: open the .txt file, " +
                        "copy all its content and paste it into ChatGPT, Claude or similar. The instructions are already included.",
                ),
            )
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            clipData = ClipData.newRawUri("", uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, tr("Enviar informe", "Send report")))
    }
}
