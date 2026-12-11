package com.obdinspector.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.obdinspector.app.ConnState
import com.obdinspector.app.ObdViewModel
import com.obdinspector.app.i18n.tr
import com.obdinspector.app.inspection.Phase

@Composable
fun InspectionScreen(vm: ObdViewModel) {
    val active by vm.phase.collectAsState()
    val samples by vm.samples.collectAsState()
    val conn by vm.connection.collectAsState()
    val connected = conn is ConnState.Connected

    val scroll = rememberScrollState()
    Column(
        Modifier.fillMaxSize().verticalScrollbar(scroll).verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            tr(
                "Inspección guiada. Haz primero el diagnóstico y luego graba cada fase en orden. " +
                    "Lo ideal es llegar con el motor frío: pídeselo al vendedor al quedar.",
                "Guided inspection. Run the diagnostics first, then record each phase in order. " +
                    "Ideally arrive with the engine cold: ask the seller when you arrange the viewing.",
            ),
            color = Muted, style = MaterialTheme.typography.bodySmall,
        )

        Phase.entries.forEach { p ->
            val s = samples.filter { it.phase == p }
            val minutes = if (s.size > 1) (s.last().t - s.first().t) / 60000.0 else 0.0
            val isActive = active == p
            Column(
                Modifier.fillMaxWidth()
                    .background(Card, RoundedCornerShape(14.dp))
                    .then(if (isActive) Modifier.border(2.dp, Accent, RoundedCornerShape(14.dp)) else Modifier)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(p.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(p.instructions, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFC9CED8))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (s.isEmpty()) tr("Sin grabar", "Not recorded") else tr("%.1f min · %d lecturas", "%.1f min · %d readings").format(minutes, s.size),
                        Modifier.weight(1f),
                        color = if (s.isEmpty()) Muted else Ok,
                    )
                    if (isActive) {
                        OutlinedButton(onClick = vm::stopPhase) { Text(tr("Terminar", "Stop")) }
                    } else {
                        Button(onClick = { vm.startPhase(p) }, enabled = connected) {
                            Text(if (s.isEmpty()) tr("Empezar", "Start") else tr("Continuar", "Resume"))
                        }
                    }
                }
            }
        }

        if (samples.isNotEmpty() && active == null) {
            Text(tr("Cuando termines, ve a la pestaña Informe.", "When you finish, go to the Report tab."), color = Muted)
        }
    }
}
