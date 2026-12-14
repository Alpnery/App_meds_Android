package pt.appmeds.medicacao.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.datetime.LocalDate
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.ScheduleType
import pt.appmeds.medicacao.domain.InteractionChecker
import pt.appmeds.medicacao.domain.MedicationCatalog
import pt.appmeds.medicacao.domain.StockRules

private val FORMS = listOf("comprimido", "cápsula", "gotas", "saqueta", "ml", "injeção", "inalação", "adesivo")
private val WEEKDAY_LABELS = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditMedicationScreen(
    initial: MedicationForm,
    today: LocalDate,
    otherMedications: List<Medication>,
    onCancel: () -> Unit,
    onSave: (Medication) -> Unit,
    onArchive: (() -> Unit)?,
) {
    var f by remember { mutableStateOf(initial.copy(startDate = initial.startDate.ifBlank { StockRules.formatDate(today) })) }
    var showErrors by remember { mutableStateOf(false) }
    var showSuggestions by remember { mutableStateOf(initial.id == 0L) }
    var confirmArchive by remember { mutableStateOf(false) }
    val errors = f.errors()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (f.id == 0L) "Novo medicamento" else "Editar") },
                navigationIcon = {
                    IconButton(onClick = onCancel) { Icon(Icons.Filled.ArrowBack, contentDescription = "Voltar") }
                },
                actions = {
                    if (onArchive != null) {
                        IconButton(onClick = { confirmArchive = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Arquivar")
                        }
                    }
                    TextButton(onClick = {
                        if (errors.isEmpty()) onSave(f.toMedication(today)) else showErrors = true
                    }) { Text("Guardar") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showErrors && errors.isNotEmpty()) {
                errors.forEach { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            // --- Medicamento ---
            SectionTitle("Medicamento")
            OutlinedTextField(
                value = f.name,
                onValueChange = { f = f.copy(name = it); showSuggestions = true },
                label = { Text("Nome") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val suggestions = if (showSuggestions) MedicationCatalog.search(f.name) else emptyList()
            suggestions.forEach { entry ->
                Card(
                    Modifier.fillMaxWidth().clickable {
                        f = f.copy(
                            name = entry.name,
                            activeSubstance = entry.substance,
                            strength = if (entry.strengths.size == 1) entry.strengths.first() else f.strength,
                            form = entry.form,
                        )
                        showSuggestions = false
                    },
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(entry.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${entry.substance} · ${entry.strengths.joinToString(" / ")} · ${entry.form}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            OutlinedTextField(
                value = f.activeSubstance,
                onValueChange = { f = f.copy(activeSubstance = it) },
                label = { Text("Substância ativa") },
                supportingText = { Text("Usada para detetar interações. Várias: separe com +") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = f.strength,
                onValueChange = { f = f.copy(strength = it) },
                label = { Text("Dosagem por unidade (ex.: 5 mg)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val catalogStrengths = MedicationCatalog.entries
                .firstOrNull { it.name.equals(f.name.trim(), ignoreCase = true) }?.strengths.orEmpty()
            if (catalogStrengths.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    catalogStrengths.forEach { s ->
                        FilterChip(selected = f.strength == s, onClick = { f = f.copy(strength = s) }, label = { Text(s) })
                    }
                }
            }
            Text("Forma", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (FORMS + listOfNotNull(f.form.takeIf { it.isNotBlank() && it !in FORMS })).forEach { form ->
                    FilterChip(selected = f.form == form, onClick = { f = f.copy(form = form) }, label = { Text(form) })
                }
            }
            OutlinedTextField(
                value = f.notes,
                onValueChange = { f = f.copy(notes = it) },
                label = { Text("Notas (ex.: tomar com comida)") },
                modifier = Modifier.fillMaxWidth(),
            )

            // Interações com os outros medicamentos, em tempo real.
            val preview = f.toMedication(today).copy(id = -1)
            val alerts = InteractionChecker.check(otherMedications + preview).filter { a -> a.medications.any { it.id == -1L } }
            alerts.forEach { AlertCard(it.severity, "${it.severity.label}: ${it.title}", it.description) }

            // --- Horário ---
            SectionTitle("Horário")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    ScheduleType.DAILY to "Todos os dias",
                    ScheduleType.WEEKDAYS to "Dias da semana",
                    ScheduleType.EVERY_N_DAYS to "De N em N dias",
                    ScheduleType.AS_NEEDED to "Se necessário",
                ).forEach { (type, label) ->
                    FilterChip(selected = f.scheduleType == type, onClick = { f = f.copy(scheduleType = type) }, label = { Text(label) })
                }
            }
            if (f.scheduleType != ScheduleType.AS_NEEDED) {
                OutlinedTextField(
                    value = f.times,
                    onValueChange = { f = f.copy(times = it) },
                    label = { Text("Horas das tomas") },
                    supportingText = { Text("Separadas por vírgula, ex.: 08:00, 20:00") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (f.scheduleType == ScheduleType.WEEKDAYS) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WEEKDAY_LABELS.forEachIndexed { i, label ->
                        val bit = 1 shl i
                        FilterChip(
                            selected = f.weekdays and bit != 0,
                            onClick = { f = f.copy(weekdays = f.weekdays xor bit) },
                            label = { Text(label) },
                        )
                    }
                }
            }
            if (f.scheduleType == ScheduleType.EVERY_N_DAYS) {
                NumberField("De quantos em quantos dias", f.everyNDays) { f = f.copy(everyNDays = it) }
            }
            if (f.scheduleType == ScheduleType.AS_NEEDED) {
                NumberField("Horas mínimas entre tomas (opcional)", f.minHoursBetween) { f = f.copy(minHoursBetween = it) }
                NumberField("Máximo de tomas por dia (opcional)", f.maxPerDay) { f = f.copy(maxPerDay = it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = f.startDate,
                    onValueChange = { f = f.copy(startDate = it) },
                    label = { Text("Início") },
                    placeholder = { Text("DD/MM/AAAA") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = f.endDate,
                    onValueChange = { f = f.copy(endDate = it) },
                    label = { Text("Fim (opcional)") },
                    placeholder = { Text("DD/MM/AAAA") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }

            // --- Dose ---
            SectionTitle("Dose")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Aumento gradual de dose")
                    Text(
                        "A dose muda por etapas a partir da data de início.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Switch(checked = f.useSteps, onCheckedChange = { f = f.copy(useSteps = it) })
            }
            if (!f.useSteps) {
                NumberField("Unidades por toma (${f.form})", f.doseUnits) { f = f.copy(doseUnits = it) }
            } else {
                f.steps.forEachIndexed { i, step ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${i + 1}.", Modifier.width(24.dp))
                        OutlinedTextField(
                            value = step.days,
                            onValueChange = { v -> f = f.copy(steps = f.steps.toMutableList().also { it[i] = step.copy(days = v) }) },
                            label = { Text("Dias (0 = sempre)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = step.units,
                            onValueChange = { v -> f = f.copy(steps = f.steps.toMutableList().also { it[i] = step.copy(units = v) }) },
                            label = { Text("Unid./toma") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { f = f.copy(steps = f.steps.filterIndexed { j, _ -> j != i }) },
                            enabled = f.steps.size > 1,
                        ) { Icon(Icons.Filled.Delete, contentDescription = "Remover etapa") }
                    }
                }
                TextButton(onClick = { f = f.copy(steps = f.steps + StepForm("7", "1")) }) { Text("+ Adicionar etapa") }
                Text(
                    "Exemplo: 7 dias com 1, 7 dias com 2, e 0 (sempre) com 3.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            // --- Stock ---
            SectionTitle("Stock")
            NumberField("Unidades em casa", f.stockUnits) { f = f.copy(stockUnits = it) }
            NumberField("Unidades por embalagem", f.unitsPerPack) { f = f.copy(unitsPerPack = it) }
            NumberField("Avisar quando restarem (dias)", f.lowStockDays) { f = f.copy(lowStockDays = it) }

            // --- Receita ---
            SectionTitle("Receita")
            OutlinedTextField(
                value = f.prescriptionExpires,
                onValueChange = { f = f.copy(prescriptionExpires = it) },
                label = { Text("Validade da receita (opcional)") },
                placeholder = { Text("DD/MM/AAAA") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            NumberField("Embalagens por levantar", f.prescriptionPacksLeft) { f = f.copy(prescriptionPacksLeft = it) }

            Spacer(Modifier.padding(24.dp))
        }
    }

    if (confirmArchive && onArchive != null) {
        AlertDialog(
            onDismissRequest = { confirmArchive = false },
            title = { Text("Arquivar ${f.name}?") },
            text = { Text("Deixa de aparecer e de dar lembretes. O histórico de tomas é mantido.") },
            confirmButton = { TextButton(onClick = { confirmArchive = false; onArchive() }) { Text("Arquivar") } },
            dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
}
