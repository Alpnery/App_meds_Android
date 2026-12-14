package pt.appmeds.medicacao.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.ScheduleType
import pt.appmeds.medicacao.domain.ScheduleRules
import pt.appmeds.medicacao.domain.StockInfo
import pt.appmeds.medicacao.domain.StockRules

private sealed interface StockDialog {
    data class Correct(val med: Medication) : StockDialog
    data class Prescription(val med: Medication) : StockDialog
}

@Composable
fun StockScreen(state: UiState, vm: AppViewModel, modifier: Modifier = Modifier) {
    var dialog by remember { mutableStateOf<StockDialog?>(null) }

    if (state.loaded && state.medications.isEmpty()) {
        EmptyState("Sem medicamentos.", modifier)
        return
    }

    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        if (state.reminders.isNotEmpty()) {
            item { SectionTitle("A tratar") }
            items(state.reminders) { AlertCard(it.severity, it.message, null) }
            item { SectionTitle("Todos os medicamentos") }
        }
        items(state.stock.sortedBy { it.daysLeft ?: Int.MAX_VALUE }, key = { it.medication.id }) { info ->
            StockCard(
                info = info,
                today = state.now.date,
                onAddPack = { fromRx -> vm.addPacks(info.medication.id, 1, fromRx) },
                onCorrect = { dialog = StockDialog.Correct(info.medication) },
                onPrescription = { dialog = StockDialog.Prescription(info.medication) },
            )
        }
    }

    when (val d = dialog) {
        is StockDialog.Correct -> {
            var text by remember(d) { mutableStateOf(ScheduleRules.formatNumber(d.med.stockUnits)) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("Stock de ${d.med.name}") },
                text = {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Unidades em casa") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        ScheduleRules.parseNumber(text)?.let { vm.setStock(d.med.id, it) }
                        dialog = null
                    }) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancelar") } },
            )
        }
        is StockDialog.Prescription -> {
            var date by remember(d) { mutableStateOf("") }
            var packs by remember(d) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("Nova receita: ${d.med.name}") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = date,
                            onValueChange = { date = it },
                            label = { Text("Validade") },
                            placeholder = { Text("DD/MM/AAAA") },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = packs,
                            onValueChange = { packs = it },
                            label = { Text("Embalagens receitadas") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        vm.setPrescription(d.med.id, date, packs.toIntOrNull() ?: 0)
                        dialog = null
                    }) { Text("Guardar") }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancelar") } },
            )
        }
        null -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StockCard(
    info: StockInfo,
    today: LocalDate,
    onAddPack: (fromPrescription: Boolean) -> Unit,
    onCorrect: () -> Unit,
    onPrescription: () -> Unit,
) {
    val med = info.medication
    val container = if (info.isLow) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(medTitle(med), fontWeight = FontWeight.SemiBold)
            Text("Em casa: ${unitsText(med.stockUnits, med.form)}")
            when {
                med.scheduleType == ScheduleType.AS_NEEDED -> Text("Toma se necessário: sem previsão de fim.", style = MaterialTheme.typography.bodySmall)
                info.runsOutOn != null -> Text(
                    "Dá para ${StockRules.dayText(info.daysLeft ?: 0)} (até ${StockRules.formatDate(info.runsOutOn)})",
                    style = MaterialTheme.typography.bodyMedium,
                )
                else -> Text("Stock suficiente para mais de 2 anos.", style = MaterialTheme.typography.bodySmall)
            }
            val rx = med.prescriptionExpiresEpochDay?.let { LocalDate.fromEpochDays(it) }
            val rxText = when {
                rx == null && med.prescriptionPacksLeft == 0 -> "Sem receita registada"
                rx == null -> "Receita: ${med.prescriptionPacksLeft} embalagem(ns) por levantar"
                rx < today -> "Receita caducada a ${StockRules.formatDate(rx)}"
                else -> "Receita válida até ${StockRules.formatDate(rx)} · ${med.prescriptionPacksLeft} embalagem(ns) por levantar"
            }
            Text(rxText, style = MaterialTheme.typography.bodySmall)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                if (med.unitsPerPack > 0) {
                    if (med.prescriptionPacksLeft > 0) {
                        FilledTonalButton(onClick = { onAddPack(true) }) { Text("Levantei 1 embalagem") }
                    } else {
                        FilledTonalButton(onClick = { onAddPack(false) }) { Text("+1 embalagem") }
                    }
                }
                OutlinedButton(onClick = onCorrect) { Text("Corrigir stock") }
                OutlinedButton(onClick = onPrescription) { Text("Nova receita") }
            }
            if (med.unitsPerPack <= 0) {
                Text(
                    "Indique as unidades por embalagem (em Editar) para registar embalagens com um toque.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
