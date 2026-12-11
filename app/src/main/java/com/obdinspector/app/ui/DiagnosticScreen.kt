package com.obdinspector.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.obdinspector.app.ConnState
import com.obdinspector.app.ObdViewModel
import com.obdinspector.app.i18n.tr
import com.obdinspector.app.obd.DtcDictionary

@Composable
fun DiagnosticScreen(vm: ObdViewModel) {
    val diag by vm.diagnostic.collectAsState()
    val running by vm.diagRunning.collectAsState()
    val conn by vm.connection.collectAsState()

    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxSize().verticalScrollbar(scroll).verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(
            onClick = vm::runDiagnostic,
            enabled = conn is ConnState.Connected && !running,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (running) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text(tr("Leyendo centralita…", "Reading ECU…"))
            } else {
                Text(tr("Ejecutar diagnóstico", "Run diagnostics"))
            }
        }
        Text(
            tr(
                "Con el contacto puesto. Lee códigos, monitores, VIN y cuándo se borraron los errores por última vez. " +
                    "Esta app nunca borra códigos.",
                "With the ignition on. Reads codes, monitors, VIN and when the codes were last cleared. " +
                    "This app never clears codes.",
            ),
            color = Muted, style = MaterialTheme.typography.bodySmall,
        )

        val d = diag ?: return@Column

        Section(tr("Identidad", "Identity")) {
            Line(tr("VIN (centralita)", "VIN (ECU)"), d.vin ?: tr("No disponible", "Not available"))
            Line(tr("Km (centralita)", "Km (ECU)"), d.ecuOdometerKm?.let { "%.0f km".format(it) } ?: tr("No disponible", "Not available"))
            Line(tr("Protocolo", "Protocol"), d.protocol)
        }

        Section(tr("Borrado de códigos", "Code clearing")) {
            Line(tr("Km desde el borrado", "Km since clearing"), d.distSinceClearKm?.let { "$it km" } ?: tr("n/d", "n/a"), flag = (d.distSinceClearKm ?: Int.MAX_VALUE) < 200)
            Line(tr("Calentamientos desde el borrado", "Warm-ups since clearing"), d.warmupsSinceClear?.toString() ?: tr("n/d", "n/a"), flag = (d.warmupsSinceClear ?: Int.MAX_VALUE) < 20)
            Line(tr("Min de motor desde el borrado", "Engine min since clearing"), d.minutesSinceClear?.toString() ?: tr("n/d", "n/a"), flag = (d.minutesSinceClear ?: Int.MAX_VALUE) < 300)
            Line(tr("Km con testigo encendido", "Km with check engine light on"), d.distWithMilKm?.let { "$it km" } ?: tr("n/d", "n/a"), flag = (d.distWithMilKm ?: 0) > 0)
        }

        d.monitors?.let { m ->
            Section(tr("Monitores de preparación", "Readiness monitors") + " (" + (if (m.diesel) tr("diésel", "diesel") else tr("gasolina", "petrol")) + ")") {
                Line(tr("Testigo de avería", "Check engine light"), if (m.milOn) tr("ENCENDIDO", "ON") else tr("Apagado", "Off"), flag = m.milOn)
                m.monitors.forEach { Line(it.name, if (it.complete) tr("Completado", "Complete") else tr("NO completado", "NOT complete"), flag = !it.complete) }
            }
        }

        Section(tr("Códigos de avería", "Fault codes")) {
            Codes(tr("Guardados", "Stored"), d.stored, Bad)
            Codes(tr("Pendientes", "Pending"), d.pending, Warn)
            Codes(tr("Permanentes", "Permanent"), d.permanent, Bad)
        }
    }
}

@Composable
fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(2.dp))
        content()
    }
}

@Composable
private fun Line(label: String, value: String, flag: Boolean = false) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = Muted)
        Text(value, color = if (flag) Bad else Color.White, fontWeight = if (flag) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun Codes(title: String, codes: List<String>, color: Color) {
    Text("$title: ${if (codes.isEmpty()) tr("ninguno", "none") else codes.size.toString()}", color = if (codes.isEmpty()) Ok else color)
    codes.forEach { code ->
        Text("  $code – ${DtcDictionary.describe(code)}", style = MaterialTheme.typography.bodyMedium)
    }
}
