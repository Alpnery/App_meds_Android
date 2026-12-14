package pt.appmeds.medicacao.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pt.appmeds.medicacao.domain.ScheduleRules
import pt.appmeds.medicacao.domain.StockRules

@Composable
fun TodayScreen(
    state: UiState,
    vm: AppViewModel,
    header: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onAddFirst: () -> Unit,
) {
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        item { header() }

        if (state.loaded && state.medications.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Ainda não tem medicamentos.", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.padding(4.dp))
                    Text(
                        "Adicione o primeiro para receber lembretes, controlar o stock e verificar interações.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.padding(8.dp))
                    Button(onClick = onAddFirst) { Text("Adicionar medicamento") }
                }
            }
            return@LazyColumn
        }

        val done = state.today.count { it.state is DoseState.Taken }
        item {
            Text(
                "${StockRules.formatDate(state.now.date)} · $done de ${state.today.size} tomas registadas",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.interactions.any() || state.reminders.any()) {
            item { SectionTitle("Avisos") }
            items(state.reminders) { AlertCard(it.severity, it.message, null) }
            items(state.interactions) { AlertCard(it.severity, "${it.severity.label}: ${it.title}", it.description) }
        }

        if (state.today.isNotEmpty()) {
            item { SectionTitle("Tomas de hoje") }
            items(state.today, key = { "${it.medication.id}-${it.time}" }) { dose -> DoseCard(dose, vm) }
        }

        if (state.asNeeded.isNotEmpty()) {
            item { SectionTitle("Se necessário") }
            items(state.asNeeded, key = { "sos-${it.medication.id}" }) { item ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(medTitle(item.medication), fontWeight = FontWeight.SemiBold)
                            val last = item.lastTakenAt?.let {
                                val day = if (it.date == state.now.date) "hoje" else StockRules.formatDate(it.date)
                                "Última toma: $day às ${ScheduleRules.formatTime(it.time)}"
                            } ?: "Sem tomas registadas"
                            Text(last, style = MaterialTheme.typography.bodySmall)
                            if (item.takenLast24h > 0) {
                                Text("${item.takenLast24h} nas últimas 24 h", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        FilledTonalButton(onClick = { vm.take(item.medication, null) }) { Text("Tomei agora") }
                    }
                }
            }
        }

        item {
            Text(
                "Os alertas de interações são uma ajuda e não substituem o médico ou o farmacêutico.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
}

@Composable
private fun DoseCard(dose: TodayDose, vm: AppViewModel) {
    val med = dose.medication
    val container = when (dose.state) {
        is DoseState.Taken -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        DoseState.Late -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    Card(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = container),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ScheduleRules.formatTime(dose.time.time),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(medTitle(med), fontWeight = FontWeight.SemiBold)
                    Text(unitsText(dose.units, med.form), style = MaterialTheme.typography.bodyMedium)
                    ScheduleRules.stepIndexOn(med, dose.time.date)?.let { i ->
                        val total = ScheduleRules.parseSteps(med.doseSteps).size
                        Text("Etapa ${i + 1} de $total", style = MaterialTheme.typography.bodySmall)
                    }
                    if (med.notes.isNotBlank()) Text(med.notes, style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (val s = dose.state) {
                    is DoseState.Taken -> {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(" Tomado às ${ScheduleRules.formatTime(s.at.time)}", Modifier.weight(1f))
                        TextButton(onClick = { vm.undo(s.logId) }) { Text("Anular") }
                    }
                    is DoseState.Skipped -> {
                        Text("Saltada", Modifier.weight(1f))
                        TextButton(onClick = { vm.undo(s.logId) }) { Text("Anular") }
                        Button(onClick = { vm.take(med, dose.time) }) { Text("Tomei") }
                    }
                    DoseState.Late, DoseState.Pending -> {
                        if (dose.state == DoseState.Late) {
                            Text("Em atraso", Modifier.weight(1f), color = MaterialTheme.colorScheme.error)
                        }
                        OutlinedButton(onClick = { vm.skip(med, dose.time) }) { Text("Saltar") }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { vm.take(med, dose.time) }) { Text("Tomei") }
                    }
                }
            }
        }
    }
}
