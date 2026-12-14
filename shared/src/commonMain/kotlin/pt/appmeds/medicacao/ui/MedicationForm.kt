package pt.appmeds.medicacao.ui

import kotlinx.datetime.LocalDate
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.ScheduleType
import pt.appmeds.medicacao.domain.DoseStep
import pt.appmeds.medicacao.domain.ScheduleRules
import pt.appmeds.medicacao.domain.StockRules

/** Uma etapa no formulário, com os campos em texto. */
data class StepForm(val days: String = "7", val units: String = "1")

/** Estado do formulário de medicamento, com todos os campos em texto para edição livre. */
data class MedicationForm(
    val id: Long = 0,
    val name: String = "",
    val activeSubstance: String = "",
    val strength: String = "",
    val form: String = "comprimido",
    val notes: String = "",
    val scheduleType: ScheduleType = ScheduleType.DAILY,
    val times: String = "08:00",
    val weekdays: Int = 0b0011111,
    val everyNDays: String = "7",
    val startDate: String = "",
    val endDate: String = "",
    val doseUnits: String = "1",
    val useSteps: Boolean = false,
    val steps: List<StepForm> = listOf(StepForm("7", "1"), StepForm("7", "2"), StepForm("0", "3")),
    val minHoursBetween: String = "",
    val maxPerDay: String = "",
    val stockUnits: String = "",
    val unitsPerPack: String = "",
    val lowStockDays: String = "7",
    val prescriptionExpires: String = "",
    val prescriptionPacksLeft: String = "",
    val archived: Boolean = false,
) {
    /** Lista de erros a mostrar; vazia se o formulário estiver válido. */
    fun errors(): List<String> = buildList {
        if (name.isBlank()) add("Indique o nome do medicamento.")
        if (scheduleType != ScheduleType.AS_NEEDED && ScheduleRules.parseTimes(times).isEmpty()) {
            add("Indique pelo menos uma hora (ex.: 08:00, 20:00).")
        }
        if (scheduleType == ScheduleType.WEEKDAYS && weekdays == 0) add("Escolha pelo menos um dia da semana.")
        if (scheduleType == ScheduleType.EVERY_N_DAYS && (everyNDays.toIntOrNull() ?: 0) < 1) {
            add("Indique de quantos em quantos dias.")
        }
        if (startDate.isNotBlank() && StockRules.parseDate(startDate) == null) add("Data de início inválida (DD/MM/AAAA).")
        if (endDate.isNotBlank() && StockRules.parseDate(endDate) == null) add("Data de fim inválida (DD/MM/AAAA).")
        if (useSteps) {
            if (parsedSteps().isEmpty()) add("Preencha as etapas de dose.")
        } else if ((ScheduleRules.parseNumber(doseUnits) ?: 0.0) <= 0.0) {
            add("Indique quantas unidades por toma.")
        }
        if (prescriptionExpires.isNotBlank() && StockRules.parseDate(prescriptionExpires) == null) {
            add("Validade da receita inválida (DD/MM/AAAA).")
        }
    }

    fun parsedSteps(): List<DoseStep> = steps.mapNotNull { s ->
        val d = s.days.trim().toIntOrNull() ?: return@mapNotNull null
        val u = ScheduleRules.parseNumber(s.units) ?: return@mapNotNull null
        if (d < 0 || u <= 0) null else DoseStep(d, u)
    }

    fun toMedication(today: LocalDate): Medication {
        val steps = if (useSteps) parsedSteps() else emptyList()
        return Medication(
            id = id,
            name = name.trim(),
            activeSubstance = activeSubstance.trim(),
            strength = strength.trim(),
            form = form.trim(),
            notes = notes.trim(),
            scheduleType = scheduleType,
            times = ScheduleRules.formatTimes(ScheduleRules.parseTimes(times)),
            weekdays = weekdays,
            everyNDays = everyNDays.toIntOrNull()?.coerceAtLeast(1) ?: 1,
            startEpochDay = (StockRules.parseDate(startDate) ?: today).toEpochDays(),
            endEpochDay = StockRules.parseDate(endDate)?.toEpochDays(),
            doseUnits = steps.firstOrNull()?.units ?: ScheduleRules.parseNumber(doseUnits) ?: 1.0,
            doseSteps = ScheduleRules.formatSteps(steps),
            minHoursBetween = minHoursBetween.toIntOrNull() ?: 0,
            maxPerDay = maxPerDay.toIntOrNull() ?: 0,
            stockUnits = ScheduleRules.parseNumber(stockUnits) ?: 0.0,
            unitsPerPack = unitsPerPack.toIntOrNull() ?: 0,
            lowStockDays = lowStockDays.toIntOrNull() ?: 7,
            prescriptionExpiresEpochDay = StockRules.parseDate(prescriptionExpires)?.toEpochDays(),
            prescriptionPacksLeft = prescriptionPacksLeft.toIntOrNull() ?: 0,
            archived = archived,
        )
    }

    companion object {
        fun from(med: Medication): MedicationForm {
            val steps = ScheduleRules.parseSteps(med.doseSteps)
            return MedicationForm(
                id = med.id,
                name = med.name,
                activeSubstance = med.activeSubstance,
                strength = med.strength,
                form = med.form,
                notes = med.notes,
                scheduleType = med.scheduleType,
                times = med.times.replace(",", ", "),
                weekdays = med.weekdays,
                everyNDays = med.everyNDays.toString(),
                startDate = StockRules.formatDate(LocalDate.fromEpochDays(med.startEpochDay)),
                endDate = med.endEpochDay?.let { StockRules.formatDate(LocalDate.fromEpochDays(it)) } ?: "",
                doseUnits = ScheduleRules.formatNumber(med.doseUnits),
                useSteps = steps.isNotEmpty(),
                steps = if (steps.isEmpty()) MedicationForm().steps
                else steps.map { StepForm(it.days.toString(), ScheduleRules.formatNumber(it.units)) },
                minHoursBetween = med.minHoursBetween.takeIf { it > 0 }?.toString() ?: "",
                maxPerDay = med.maxPerDay.takeIf { it > 0 }?.toString() ?: "",
                stockUnits = ScheduleRules.formatNumber(med.stockUnits),
                unitsPerPack = med.unitsPerPack.takeIf { it > 0 }?.toString() ?: "",
                lowStockDays = med.lowStockDays.toString(),
                prescriptionExpires = med.prescriptionExpiresEpochDay
                    ?.let { StockRules.formatDate(LocalDate.fromEpochDays(it)) } ?: "",
                prescriptionPacksLeft = med.prescriptionPacksLeft.takeIf { it > 0 }?.toString() ?: "",
                archived = med.archived,
            )
        }
    }
}
