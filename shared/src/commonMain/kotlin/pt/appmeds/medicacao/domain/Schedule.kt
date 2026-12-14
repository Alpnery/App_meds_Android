package pt.appmeds.medicacao.domain

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.ScheduleType

/** Uma etapa de dose: durante [days] dias (0 = sem fim), tomar [units] unidades por toma. */
data class DoseStep(val days: Int, val units: Double)

object ScheduleRules {

    /** "08:00, 20:30" -> [08:00, 20:30], ordenado e sem repetidos. Ignora entradas inválidas. */
    fun parseTimes(text: String): List<LocalTime> =
        text.split(',', ';', ' ')
            .mapNotNull { parseTime(it) }
            .distinct()
            .sorted()

    fun parseTime(raw: String): LocalTime? {
        val s = raw.trim().replace('h', ':').replace('.', ':')
        if (s.isEmpty()) return null
        val parts = s.split(':')
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = if (parts.size > 1 && parts[1].isNotEmpty()) parts[1].toIntOrNull() ?: return null else 0
        if (hour !in 0..23 || minute !in 0..59) return null
        return LocalTime(hour, minute)
    }

    fun formatTimes(times: List<LocalTime>): String = times.joinToString(",") { formatTime(it) }

    fun formatTime(t: LocalTime): String =
        "${t.hour.toString().padStart(2, '0')}:${t.minute.toString().padStart(2, '0')}"

    /** "7:1;7:2;0:3" -> etapas. Também aceita vírgula decimal ("0,5"). */
    fun parseSteps(text: String): List<DoseStep> =
        text.split(';', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { part ->
                val pieces = part.split(':')
                if (pieces.size != 2) return@mapNotNull null
                val days = pieces[0].trim().toIntOrNull() ?: return@mapNotNull null
                val units = parseNumber(pieces[1]) ?: return@mapNotNull null
                if (days < 0 || units <= 0) null else DoseStep(days, units)
            }

    fun formatSteps(steps: List<DoseStep>): String =
        steps.joinToString(";") { "${it.days}:${formatNumber(it.units)}" }

    fun parseNumber(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    fun formatNumber(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString()
        else value.toString().replace('.', ',')

    /** Máscara de dias da semana: segunda = bit 0 ... domingo = bit 6. */
    fun weekdayBit(date: LocalDate): Int = 1 shl (date.dayOfWeek.isoDayNumber - 1)

    fun isActiveOn(med: Medication, date: LocalDate): Boolean {
        val day = date.toEpochDays()
        if (day < med.startEpochDay) return false
        val end = med.endEpochDay
        if (end != null && day > end) return false
        return true
    }

    /** Há tomas previstas neste dia? (Falso para "se necessário".) */
    fun isScheduledOn(med: Medication, date: LocalDate): Boolean {
        if (med.archived || !isActiveOn(med, date)) return false
        return when (med.scheduleType) {
            ScheduleType.DAILY -> true
            ScheduleType.WEEKDAYS -> med.weekdays and weekdayBit(date) != 0
            ScheduleType.EVERY_N_DAYS -> {
                val n = med.everyNDays.coerceAtLeast(1)
                (date.toEpochDays() - med.startEpochDay) % n == 0L
            }
            ScheduleType.AS_NEEDED -> false
        }
    }

    /** Unidades por toma neste dia, tendo em conta as etapas (aumento gradual de dose). */
    fun unitsOn(med: Medication, date: LocalDate): Double {
        val steps = parseSteps(med.doseSteps)
        if (steps.isEmpty()) return med.doseUnits
        var dayIndex = date.toEpochDays() - med.startEpochDay
        if (dayIndex < 0) return steps.first().units
        for (step in steps) {
            if (step.days == 0 || dayIndex < step.days) return step.units
            dayIndex -= step.days
        }
        // Depois da última etapa com duração, mantém a última dose.
        return steps.last().units
    }

    /** Índice (a começar em 0) da etapa em vigor, ou nulo se não houver etapas. */
    fun stepIndexOn(med: Medication, date: LocalDate): Int? {
        val steps = parseSteps(med.doseSteps)
        if (steps.isEmpty()) return null
        var dayIndex = (date.toEpochDays() - med.startEpochDay).coerceAtLeast(0)
        steps.forEachIndexed { i, step ->
            if (step.days == 0 || dayIndex < step.days) return i
            dayIndex -= step.days
        }
        return steps.lastIndex
    }

    /** Horas das tomas previstas num dia. */
    fun dosesOn(med: Medication, date: LocalDate): List<LocalDateTime> =
        if (!isScheduledOn(med, date)) emptyList()
        else parseTimes(med.times).map { LocalDateTime(date, it) }

    /** Próxima toma prevista estritamente depois de [after], procurando até [maxDays] dias à frente. */
    fun nextDoseAfter(med: Medication, after: LocalDateTime, maxDays: Int = 400): LocalDateTime? {
        var date = after.date
        repeat(maxDays) {
            dosesOn(med, date).firstOrNull { it > after }?.let { return it }
            date = date.plus(1, DateTimeUnit.DAY)
        }
        return null
    }

    /**
     * Consumo médio de unidades por dia a partir de [from], usado para prever quando acaba o stock.
     * Para "se necessário" devolve 0 (o consumo real é estimado pelo histórico).
     */
    fun averageDailyUnits(med: Medication, from: LocalDate, horizonDays: Int = 28): Double {
        if (med.scheduleType == ScheduleType.AS_NEEDED) return 0.0
        var total = 0.0
        var date = from
        repeat(horizonDays) {
            total += dosesOn(med, date).size * unitsOn(med, date)
            date = date.plus(1, DateTimeUnit.DAY)
        }
        return total / horizonDays
    }

    /**
     * Dia em que o stock deixa de chegar, simulando toma a toma a partir de [now]
     * (respeita as etapas de dose). Nulo se não houver consumo previsto.
     */
    fun stockRunsOutOn(med: Medication, now: LocalDateTime, maxDays: Int = 730): LocalDate? {
        if (med.scheduleType == ScheduleType.AS_NEEDED) return null
        var left = med.stockUnits
        var date = now.date
        repeat(maxDays) {
            val units = unitsOn(med, date)
            for (dose in dosesOn(med, date)) {
                if (dose <= now) continue
                left -= units
                if (left < 0) return date
            }
            date = date.plus(1, DateTimeUnit.DAY)
        }
        return null
    }
}
