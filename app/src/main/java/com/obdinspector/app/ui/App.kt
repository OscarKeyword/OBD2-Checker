package com.obdinspector.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.obdinspector.app.ConnState
import com.obdinspector.app.FoundDevice
import com.obdinspector.app.ObdViewModel
import com.obdinspector.app.i18n.tr

private data class Tab(val es: String, val en: String, val icon: ImageVector) {
    val label: String get() = tr(es, en)
}

private val tabs = listOf(
    Tab("Panel", "Dashboard", Icons.Filled.Home),
    Tab("Diagnóstico", "Diagnostics", Icons.Filled.Build),
    Tab("Inspección", "Inspection", Icons.Filled.PlayArrow),
    Tab("Informe", "Report", Icons.Filled.Share),
)

/** Permisos de Bluetooth según la versión de Android. */
private fun bluetoothPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION) // necesario para buscar BLE en Android 11 o anterior
    }

@Composable
fun App(vm: ObdViewModel = viewModel()) {
    val context = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    LaunchedEffect(Unit) {
        val missing = bluetoothPermissions().filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) permLauncher.launch(missing.toTypedArray())
    }

    var tab by rememberSaveable { mutableStateOf(0) }
    var showPicker by remember { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val conn by vm.connection.collectAsState()

    // El botón "atrás" del móvil cierra los ajustes
    BackHandler(enabled = showSettings) { showSettings = false }

    Scaffold(
        topBar = {
            ConnectionBar(
                state = conn,
                settingsOpen = showSettings,
                onConnect = { showPicker = true },
                onSettings = { showSettings = !showSettings },
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i && !showSettings,
                        onClick = { tab = i; showSettings = false },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (showSettings) {
                SettingsScreen(vm, onConnect = { showPicker = true }, onClose = { showSettings = false })
            } else {
                when (tab) {
                    0 -> DashboardScreen(vm)
                    1 -> DiagnosticScreen(vm)
                    2 -> InspectionScreen(vm)
                    else -> ReportScreen(vm)
                }
            }
        }
    }

    if (showPicker) {
        DevicePicker(
            vm = vm,
            onPick = { vm.connect(it); showPicker = false },
            onDismiss = { showPicker = false },
        )
    }
}

@Composable
private fun ConnectionBar(state: ConnState, settingsOpen: Boolean, onConnect: () -> Unit, onSettings: () -> Unit) {
    Surface(color = Card) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val (dot, text) = when (state) {
                ConnState.Disconnected -> Muted to tr("Sin conexión", "Not connected")
                is ConnState.Connecting -> Warn to tr("Conectando con ${state.name}…", "Connecting to ${state.name}…")
                is ConnState.Connected -> Ok to tr("Conectado a ${state.name}", "Connected to ${state.name}")
                is ConnState.Failed -> Bad to state.message
            }
            Box(Modifier.size(10.dp).background(dot, CircleShape))
            Spacer(Modifier.width(10.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            if (state is ConnState.Disconnected || state is ConnState.Failed) {
                Button(onClick = onConnect) { Text(tr("Conectar", "Connect")) }
            }
            // Engranaje de ajustes; la desconexión está dentro de Ajustes
            IconButton(onClick = onSettings) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = tr("Ajustes", "Settings"),
                    tint = if (settingsOpen) Accent else Color.White,
                )
            }
        }
    }
}

/**
 * Selector de adaptador con dos listas:
 *  - Cerca (BLE): se buscan al abrir. Los adaptadores BLE no se emparejan en Ajustes.
 *  - Emparejados: adaptadores de Bluetooth clásico emparejados en Ajustes.
 */
@Composable
private fun DevicePicker(vm: ObdViewModel, onPick: (FoundDevice) -> Unit, onDismiss: () -> Unit) {
    val scanResults by vm.scanResults.collectAsState()
    val scanning by vm.scanning.collectAsState()
    val paired = remember { vm.pairedDevices() }

    LaunchedEffect(Unit) { vm.startScan() }
    DisposableEffect(Unit) { onDispose { vm.stopScan() } }

    val pairedOnly = paired.filter { p -> scanResults.none { it.device.address == p.device.address } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Elige el adaptador OBD2", "Choose the OBD2 adapter")) },
        text = {
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                        Text(tr("Cerca (BLE)", "Nearby (BLE)"), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (scanning) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            TextButton(onClick = vm::startScan) { Text(tr("Buscar de nuevo", "Search again")) }
                        }
                    }
                }
                if (scanResults.isEmpty()) {
                    item {
                        Text(
                            if (scanning) tr("Buscando… Enchufa el adaptador y pon el contacto.", "Searching… Plug in the adapter and turn the ignition on.")
                            else tr("No se ha encontrado ningún adaptador BLE.", "No BLE adapter found.") +
                                if (Build.VERSION.SDK_INT < 31) tr(
                                    " En este Android, la ubicación del móvil debe estar activada para buscar.",
                                    " On this Android version, location must be turned on to search.",
                                ) else "",
                            color = Muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                items(scanResults, key = { "ble_" + it.device.address }) { d -> DeviceRow(d, onPick) }

                item {
                    Text(
                        tr("Emparejados (Bluetooth)", "Paired (Bluetooth)"),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 14.dp, bottom = 4.dp),
                    )
                }
                if (pairedOnly.isEmpty()) {
                    item {
                        Text(
                            tr(
                                "Ninguno. Los adaptadores de Bluetooth clásico se emparejan en Ajustes > Bluetooth (PIN 1234 o 0000).",
                                "None. Classic Bluetooth adapters are paired in Settings > Bluetooth (PIN 1234 or 0000).",
                            ),
                            color = Muted,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                items(pairedOnly, key = { "bt_" + it.device.address }) { d -> DeviceRow(d, onPick) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Cerrar", "Close")) } },
    )
}

@Composable
private fun DeviceRow(d: FoundDevice, onPick: (FoundDevice) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onPick(d) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(d.name, style = MaterialTheme.typography.titleMedium)
            Text(d.device.address, color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            if (d.ble) "BLE" else "Bluetooth",
            color = Accent,
            fontSize = 11.sp,
            modifier = Modifier
                .border(1.dp, Accent, RoundedCornerShape(6.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
