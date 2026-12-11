package com.obdinspector.app.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.obdinspector.app.ConnState
import com.obdinspector.app.ObdViewModel
import com.obdinspector.app.i18n.AppLanguage
import com.obdinspector.app.i18n.Lang
import com.obdinspector.app.i18n.tr

/**
 * Ajustes, abiertos desde el engranaje de la barra superior.
 * - Conexión: estado del adaptador y botón para desconectar (o conectar).
 * - Idioma: se aplica al pulsar Guardar; toda la interfaz cambia al momento,
 *   esté o no conectado el adaptador (la lectura de datos no se interrumpe).
 */
@Suppress("DEPRECATION") // Icons.Filled.ArrowBack: se mantiene por compatibilidad con la versión de iconos del proyecto
@Composable
fun SettingsScreen(vm: ObdViewModel, onConnect: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val conn by vm.connection.collectAsState()
    var selected by rememberSaveable { mutableStateOf(AppLanguage.current) }
    val scroll = rememberScrollState()

    Column(Modifier.fillMaxSize()) {
        // Cabecera con flecha para volver
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.ArrowBack, contentDescription = tr("Volver", "Back"), tint = Color.White)
            }
            Text(tr("Ajustes", "Settings"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }

        Column(
            Modifier.fillMaxSize().verticalScrollbar(scroll).verticalScroll(scroll).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section(tr("Conexión", "Connection")) {
                val (dot, text) = when (val s = conn) {
                    ConnState.Disconnected -> Muted to tr("Sin conexión", "Not connected")
                    is ConnState.Connecting -> Warn to tr("Conectando con ${s.name}…", "Connecting to ${s.name}…")
                    is ConnState.Connected -> Ok to tr("Conectado a ${s.name}", "Connected to ${s.name}")
                    is ConnState.Failed -> Bad to s.message
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(dot, CircleShape))
                    Spacer(Modifier.width(10.dp))
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
                when (conn) {
                    is ConnState.Connected -> OutlinedButton(
                        onClick = vm::disconnect,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Bad),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Bad),
                    ) { Text(tr("Desconectar", "Disconnect")) }
                    is ConnState.Connecting -> {}
                    else -> OutlinedButton(
                        onClick = onConnect,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    ) { Text(tr("Conectar adaptador", "Connect adapter")) }
                }
            }

            Section(tr("Idioma", "Language")) {
                Column(Modifier.selectableGroup()) {
                    Lang.entries.forEach { lang ->
                        Row(
                            Modifier.fillMaxWidth().clickable { selected = lang }.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selected == lang,
                                onClick = { selected = lang },
                                colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = Muted),
                            )
                            Text(lang.nativeName, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Text(
                    tr(
                        "Afecta a toda la app y a los informes que exportes a partir de ahora.",
                        "Applies to the whole app and to any reports you export from now on.",
                    ),
                    color = Muted,
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(
                    onClick = {
                        AppLanguage.save(context, selected)
                        Toast.makeText(context, tr("Ajustes guardados", "Settings saved"), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                ) { Text(tr("Guardar", "Save")) }
            }
        }
    }
}
