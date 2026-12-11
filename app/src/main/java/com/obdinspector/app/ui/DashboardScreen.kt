package com.obdinspector.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.obdinspector.app.ObdViewModel
import com.obdinspector.app.i18n.tr
import com.obdinspector.app.obd.Pids

@Composable
fun DashboardScreen(vm: ObdViewModel) {
    val live by vm.live.collectAsState()
    var helpKey by remember { mutableStateOf<String?>(null) }
    val keys = Pids.dashboardOrder.filter { it in live }

    if (keys.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                tr(
                    "Conecta el adaptador para ver los datos en vivo.\n\nSolo aparecen los datos que tu coche ofrece por OBD2.",
                    "Connect the adapter to see live data.\n\nOnly the data your car provides over OBD2 is shown.",
                ),
                color = Muted,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = Modifier.fillMaxSize().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(keys) { key ->
            val meta = Pids.meta.getValue(key)
            val v = live.getValue(key)
            Gauge(
                label = meta.label,
                value = "%.${meta.decimals}f".format(v),
                unit = meta.unit,
                valueColor = colorFor(key, v),
                onHelp = if (key in PidHelpTexts.texts) ({ helpKey = key }) else null,
            )
        }
    }

    helpKey?.let { key ->
        val help = PidHelpTexts.texts[key]
        val label = Pids.meta[key]?.label ?: key
        if (help != null) HelpDialog(label, help, onDismiss = { helpKey = null })
    }
}

@Composable
private fun Gauge(label: String, value: String, unit: String, valueColor: Color, onHelp: (() -> Unit)?) {
    Box(Modifier.fillMaxWidth().background(Card, RoundedCornerShape(14.dp))) {
        Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)) {
            // Etiqueta en una sola línea: así todos los valores quedan a la misma altura en la cuadrícula
            Text(
                label,
                color = Muted,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 30.dp),
            )
            // Valor y unidad en la misma línea, alineados por la base del texto
            Row(Modifier.padding(top = 6.dp)) {
                Text(
                    value,
                    color = valueColor,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    " $unit",
                    color = Muted,
                    fontSize = 14.sp,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
        if (onHelp != null) {
            // Zona táctil de 40 dp para que sea fácil de pulsar, con el círculo "?" pequeño dentro
            Box(
                Modifier.align(Alignment.TopEnd).size(40.dp).clickable(onClick = onHelp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(22.dp).border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("?", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun HelpDialog(label: String, help: PidHelp, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                HelpBlock(tr("Qué mide", "What it measures"), help.what, Accent)
                HelpBlock(tr("Valores normales", "Normal values"), help.normal, Ok)
                HelpBlock(tr("Cuándo preocuparse", "When to worry"), help.worry, Warn)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Entendido", "Got it")) } },
    )
}

@Composable
private fun HelpBlock(title: String, body: String, color: Color) {
    Text(title, color = color, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
    Text(body, style = MaterialTheme.typography.bodyMedium)
}

/** Colores de aviso sencillos para lectura rápida mientras se conduce. */
private fun colorFor(key: String, v: Double): Color = when (key) {
    "coolant" -> when { v > 105 -> Bad; v < 70 -> Accent; else -> Color.White }
    "oil" -> when { v > 125 -> Bad; v < 70 -> Accent; else -> Color.White }
    "voltage_bat" -> when { v < 12.0 || v > 15.0 -> Bad; else -> Color.White }
    "stft1", "ltft1" -> if (kotlin.math.abs(v) > 10) Warn else Color.White
    else -> Color.White
}
