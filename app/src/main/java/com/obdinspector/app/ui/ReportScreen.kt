package com.obdinspector.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.obdinspector.app.ObdViewModel
import com.obdinspector.app.i18n.AppLanguage
import com.obdinspector.app.i18n.tr
import com.obdinspector.app.inspection.Currency
import com.obdinspector.app.inspection.Rules
import com.obdinspector.app.report.ReportBuilder

@Composable
fun ReportScreen(vm: ObdViewModel) {
    val context = LocalContext.current
    val car by vm.car.collectAsState()
    val diag by vm.diagnostic.collectAsState()
    val samples by vm.samples.collectAsState()
    var confirmReset by remember { mutableStateOf(false) }

    val lang = AppLanguage.current
    val findings = remember(diag, samples, car, lang) { Rules.analyze(diag, samples, car) }

    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxSize().verticalScrollbar(scroll).verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Section(tr("Datos del coche", "Car details")) {
            Field(tr("Marca y modelo", "Make and model"), car.makeModel) { v -> vm.updateCar { it.copy(makeModel = v) } }
            Field(tr("Año", "Year"), car.year, KeyboardType.Number) { v -> vm.updateCar { it.copy(year = v) } }
            Field(tr("Matrícula (rego)", "Rego / plate"), car.plate) { v -> vm.updateCar { it.copy(plate = v) } }
            Field(tr("VIN del chasis / papeles", "VIN on chassis / papers"), car.vinPlate) { v -> vm.updateCar { it.copy(vinPlate = v.uppercase()) } }
            Field(tr("Km en el cuadro", "Odometer (km)"), car.dashKm, KeyboardType.Number) { v -> vm.updateCar { it.copy(dashKm = v) } }
            PriceField(
                price = car.price,
                currency = car.currency,
                onPrice = { v -> vm.updateCar { it.copy(price = v) } },
                onCurrency = { c -> vm.updateCar { it.copy(currency = c) } },
            )
            Field(tr("Lugar", "Location"), car.location) { v -> vm.updateCar { it.copy(location = v) } }
            Field(tr("Notas (ruidos, humo, golpes…)", "Notes (noises, smoke, damage…)"), car.notes, singleLine = false) { v -> vm.updateCar { it.copy(notes = v) } }
        }

        Section(tr("Conclusiones automáticas", "Automatic findings")) {
            findings.forEach { f ->
                Text("${f.severity.label} · ${f.title}", color = f.severity.color(), fontWeight = FontWeight.SemiBold)
                Text(f.detail, style = MaterialTheme.typography.bodySmall, color = Muted)
            }
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                try {
                    val uris = ReportBuilder.buildFiles(context, car, diag, samples, findings)
                    ReportBuilder.share(context, uris, car)
                } catch (e: Exception) {
                    Toast.makeText(context, tr("No se pudo generar el informe: ", "Couldn't create the report: ") + e.message, Toast.LENGTH_LONG).show()
                }
            },
        ) { Text(tr("Exportar y enviar informe (PDF + TXT para IA)", "Export and send report (PDF + TXT for AI)")) }

        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { confirmReset = true }) {
            Text(tr("Nueva inspección", "New inspection"))
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(tr("¿Empezar una inspección nueva?", "Start a new inspection?")) },
            text = { Text(tr("Se borrarán los datos, el diagnóstico y las grabaciones de este coche. Exporta antes el informe si lo necesitas.", "This car's details, diagnostics and recordings will be deleted. Export the report first if you need it.")) },
            confirmButton = { TextButton(onClick = { vm.clearInspection(); confirmReset = false }) { Text(tr("Borrar y empezar", "Delete and start")) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(tr("Cancelar", "Cancel")) } },
        )
    }
}

/** Precio pedido: el número a la izquierda y el selector de moneda a la derecha. */
@Composable
private fun PriceField(price: String, currency: Currency, onPrice: (String) -> Unit, onCurrency: (Currency) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        OutlinedTextField(
            value = price,
            onValueChange = onPrice,
            label = { Text(tr("Precio pedido", "Asking price")) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Box {
            OutlinedButton(
                onClick = { open = true },
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier.height(56.dp),
            ) { Text("${currency.symbol} ${currency.code} ▾") }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                Currency.entries.forEach { c ->
                    DropdownMenuItem(
                        text = { Text("${c.symbol}  ${c.label} (${c.code})") },
                        onClick = { onCurrency(c); open = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
    )
}
