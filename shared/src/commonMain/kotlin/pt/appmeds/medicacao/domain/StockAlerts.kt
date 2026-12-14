package pt.appmeds.medicacao.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.ScheduleType

data class StockInfo(
    val medication: Medication,
    /** Dia em que o stock deixa de chegar (nulo se não houver consumo previsto). */
    val runsOutOn: LocalDate?,
    /** Dias completos de medicação que restam (nulo se não houver consumo previsto). */
    val daysLeft: Int?,
    val isLow: Boolean,
)

enum class ReminderKind { LOW_STOCK, OUT_OF_STOCK, ASK_PRESCRIPTION, PRESCRIPTION_EXPIRING, PRESCRIPTION_EXPIRED }

data class StockReminder(
    val kind: ReminderKind,
    val medication: Medication,
    val message: String,
    val severity: Severity,
)

object StockRules {

    /** Dias de antecedência para avisar que a receita está a acabar. */
    const val PRESCRIPTION_WARNING_DAYS = 14

    fun stockInfo(med: Medication, now: LocalDateTime): StockInfo {
        val runsOut = ScheduleRules.stockRunsOutOn(med, now)
        val days = runsOut?.let { now.date.daysUntil(it) }
        val low = med.scheduleType != ScheduleType.AS_NEEDED && days != null && days <= med.lowStockDays
        return StockInfo(med, runsOut, days, low)
    }

    fun reminders(meds: List<Medication>, now: LocalDateTime): List<StockReminder> {
        val today = now.date
        val result = mutableListOf<StockReminder>()
        for (med in meds.filter { !it.archived }) {
            val info = stockInfo(med, now)
            val days = info.daysLeft

            if (med.stockUnits <= 0 && med.scheduleType != ScheduleType.AS_NEEDED) {
                result += StockReminder(ReminderKind.OUT_OF_STOCK, med, "Sem stock de ${med.name}.", Severity.SEVERE)
            } else if (info.isLow && days != null) {
                result += StockReminder(
                    ReminderKind.LOW_STOCK, med,
                    "${med.name}: restam ${dayText(days)} de medicação (acaba a ${formatDate(info.runsOutOn!!)}).",
                    if (days <= 2) Severity.SEVERE else Severity.MODERATE,
                )
            }

            // Receita: pedir nova se não há embalagens por levantar e o stock vai acabar em breve.
            val needsMedicine = med.scheduleType != ScheduleType.AS_NEEDED &&
                days != null && days <= med.lowStockDays + PRESCRIPTION_WARNING_DAYS
            val expires = med.prescriptionExpiresEpochDay?.let { LocalDate.fromEpochDays(it) }
            val expired = expires != null && expires < today
            val noPacksLeft = med.prescriptionPacksLeft <= 0 || expired

            if (needsMedicine && noPacksLeft) {
                result += StockReminder(
                    ReminderKind.ASK_PRESCRIPTION, med,
                    "Peça nova receita de ${med.name}: o stock dá para ${dayText(days!!)} e não há embalagens por levantar.",
                    Severity.MODERATE,
                )
            } else if (expires != null && med.prescriptionPacksLeft > 0) {
                val untilExpiry = today.daysUntil(expires)
                if (expired) {
                    result += StockReminder(
                        ReminderKind.PRESCRIPTION_EXPIRED, med,
                        "A receita de ${med.name} caducou a ${formatDate(expires)} com embalagens por levantar.",
                        Severity.CAUTION,
                    )
                } else if (untilExpiry <= PRESCRIPTION_WARNING_DAYS) {
                    result += StockReminder(
                        ReminderKind.PRESCRIPTION_EXPIRING, med,
                        "A receita de ${med.name} caduca em ${dayText(untilExpiry)}: " +
                            "levante as ${med.prescriptionPacksLeft} embalagem(ns) em falta ou peça renovação.",
                        Severity.CAUTION,
                    )
                }
            }
        }
        return result.sortedBy { it.severity.ordinal }
    }

    fun dayText(days: Int): String = when (days) {
        0 -> "menos de 1 dia"
        1 -> "1 dia"
        else -> "$days dias"
    }

    fun formatDate(date: LocalDate): String =
        "${date.day.toString().padStart(2, '0')}/${date.month.number.toString().padStart(2, '0')}/${date.year}"

    /** Aceita "31/12/2026", "31-12-2026" ou "2026-12-31". */
    fun parseDate(text: String): LocalDate? {
        val parts = text.trim().split('/', '-', '.').map { it.trim() }
        if (parts.size != 3) return null
        val nums = parts.map { it.toIntOrNull() ?: return null }
        return runCatching {
            if (parts[0].length == 4) LocalDate(nums[0], nums[1], nums[2])
            else LocalDate(if (nums[2] < 100) 2000 + nums[2] else nums[2], nums[1], nums[0])
        }.getOrNull()
    }
}
