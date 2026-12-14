package pt.appmeds.medicacao.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import pt.appmeds.medicacao.data.DoseStatus
import pt.appmeds.medicacao.domain.ScheduleRules
import pt.appmeds.medicacao.domain.StockRules

@Composable
fun HistoryScreen(state: UiState, vm: AppViewModel, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdherenceCard("Últimos 7 dias", state.adherence7, Modifier.weight(1f))
                AdherenceCard("Últimos 30 dias", state.adherence30, Modifier.weight(1f))
            }
        }
        if (state.history.isEmpty()) {
            item { EmptyState("Ainda não há tomas registadas.") }
        }
        state.history.forEach { day ->
            item(key = "d-${day.date}") {
                val label = if (day.date == state.now.date) "Hoje" else StockRules.formatDate(day.date)
                SectionTitle(label)
            }
            items(day.entries, key = { it.first.id }) { (log, med) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    val at = vmTime(state, log.actionAt)
                    Text(at, Modifier.padding(end = 12.dp), fontWeight = FontWeight.SemiBold)
                    Column(Modifier.weight(1f)) {
                        Text(med?.let { medTitle(it) } ?: "Medicamento arquivado")
                        val what = if (log.status == DoseStatus.TAKEN) {
                            "Tomado · ${unitsText(log.units, med?.form ?: "unidade")}"
                        } else "Saltada"
                        Text(what, style = MaterialTheme.typography.bodySmall)
                    }
                    if (day.date == state.now.date) {
                        TextButton(onClick = { vm.undo(log.id) }) { Text("Anular") }
                    }
                }
            }
        }
    }
}

private fun vmTime(@Suppress("UNUSED_PARAMETER") state: UiState, millis: Long): String =
    ScheduleRules.formatTime(
        Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault()).time,
    )

@Composable
private fun AdherenceCard(title: String, a: Adherence, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(
                a.percent?.let { "$it%" } ?: "—",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text("${a.taken} de ${a.expected} tomas", style = MaterialTheme.typography.bodySmall)
        }
    }
}
