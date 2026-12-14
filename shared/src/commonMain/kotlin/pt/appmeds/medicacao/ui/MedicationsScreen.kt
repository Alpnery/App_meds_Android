package pt.appmeds.medicacao.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.ScheduleType
import pt.appmeds.medicacao.domain.ScheduleRules

@Composable
fun MedicationsScreen(state: UiState, onEdit: (Medication) -> Unit, modifier: Modifier = Modifier) {
    if (state.loaded && state.medications.isEmpty()) {
        EmptyState("Toque em + para adicionar um medicamento.", modifier)
        return
    }
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        items(state.medications, key = { it.id }) { med ->
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onEdit(med) }) {
                Column(Modifier.padding(12.dp)) {
                    Text(medTitle(med), fontWeight = FontWeight.SemiBold)
                    if (med.activeSubstance.isNotBlank()) {
                        Text(med.activeSubstance, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(scheduleSummary(med, state), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private val WEEKDAY_SHORT = listOf("seg", "ter", "qua", "qui", "sex", "sáb", "dom")

fun scheduleSummary(med: Medication, state: UiState): String {
    val times = ScheduleRules.parseTimes(med.times).joinToString(", ") { ScheduleRules.formatTime(it) }
    val units = unitsText(ScheduleRules.unitsOn(med, state.now.date), med.form)
    val steps = ScheduleRules.parseSteps(med.doseSteps)
    val stepText = if (steps.isEmpty()) "" else {
        val i = ScheduleRules.stepIndexOn(med, state.now.date) ?: 0
        " · aumento gradual (etapa ${i + 1} de ${steps.size})"
    }
    return when (med.scheduleType) {
        ScheduleType.DAILY -> "Todos os dias às $times · $units$stepText"
        ScheduleType.WEEKDAYS -> {
            val days = WEEKDAY_SHORT.filterIndexed { i, _ -> med.weekdays and (1 shl i) != 0 }.joinToString(", ")
            "$days às $times · $units$stepText"
        }
        ScheduleType.EVERY_N_DAYS -> "De ${med.everyNDays} em ${med.everyNDays} dias às $times · $units$stepText"
        ScheduleType.AS_NEEDED -> buildString {
            append("Se necessário · $units")
            if (med.minHoursBetween > 0) append(" · mínimo ${med.minHoursBetween} h entre tomas")
            if (med.maxPerDay > 0) append(" · máx. ${med.maxPerDay}/dia")
        }
    }
}
