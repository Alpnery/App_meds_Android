package pt.appmeds.medicacao.data

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant
import pt.appmeds.medicacao.domain.StockRules

/** Avisa a plataforma (Android, iOS...) de que os lembretes têm de ser recalculados. */
fun interface ReminderScheduler {
    suspend fun reschedule()
}

/** Resultado de registar uma toma. */
sealed interface RecordResult {
    data class Recorded(val log: DoseLog) : RecordResult

    /** Esta toma já foi registada. */
    data class AlreadyTaken(val at: LocalDateTime) : RecordResult

    /** "Se necessário": ainda não passou o intervalo mínimo desde a última toma. */
    data class TooSoon(val lastAt: LocalDateTime, val minHours: Int) : RecordResult

    /** "Se necessário": já atingiu o máximo de tomas nas últimas 24 horas. */
    data class MaxPerDayReached(val count: Int) : RecordResult
}

class MedicationRepository(
    private val db: AppDatabase,
    private val scheduler: ReminderScheduler = ReminderScheduler {},
    private val clock: Clock = Clock.System,
    private val timeZone: () -> TimeZone = { TimeZone.currentSystemDefault() },
) {
    private val meds get() = db.medicationDao()
    private val logs get() = db.doseLogDao()

    fun now(): LocalDateTime = clock.now().toLocalDateTime(timeZone())

    fun toMillis(dateTime: LocalDateTime): Long = dateTime.toInstant(timeZone()).toEpochMilliseconds()

    fun toLocal(millis: Long): LocalDateTime = Instant.fromEpochMilliseconds(millis).toLocalDateTime(timeZone())

    fun observeMedications(): Flow<List<Medication>> = meds.observeActive()

    fun observeLogsSince(since: LocalDateTime): Flow<List<DoseLog>> = logs.observeSince(toMillis(since))

    suspend fun activeMedications(): List<Medication> = meds.getActive()

    suspend fun logsSince(since: LocalDateTime): List<DoseLog> = logs.getSince(toMillis(since))

    suspend fun medication(id: Long): Medication? = meds.get(id)

    suspend fun save(medication: Medication): Long {
        val id = if (medication.id == 0L) meds.upsert(medication) else { meds.update(medication); medication.id }
        scheduler.reschedule()
        return id
    }

    /** Arquiva (deixa de aparecer e de lembrar), mantendo o histórico. */
    suspend fun archive(id: Long) {
        val med = meds.get(id) ?: return
        meds.update(med.copy(archived = true))
        scheduler.reschedule()
    }

    /**
     * Regista uma toma (ou toma saltada) e desconta o stock.
     * Sem [force], recusa tomas duplicadas e, para "se necessário", tomas cedo demais.
     */
    suspend fun record(
        medicationId: Long,
        scheduledAt: LocalDateTime?,
        status: DoseStatus = DoseStatus.TAKEN,
        units: Double? = null,
        force: Boolean = false,
    ): RecordResult {
        val med = requireNotNull(meds.get(medicationId)) { "Medicamento $medicationId não existe" }
        val now = now()
        val nowMillis = toMillis(now)

        if (!force && status == DoseStatus.TAKEN) {
            if (scheduledAt != null) {
                val existing = logs.findForScheduled(medicationId, toMillis(scheduledAt))
                    .firstOrNull { it.status == DoseStatus.TAKEN }
                if (existing != null) return RecordResult.AlreadyTaken(toLocal(existing.actionAt))
            } else {
                val dayAgo = toMillis(now.minusHours(24))
                val recent = logs.takenSince(medicationId, dayAgo)
                val last = recent.firstOrNull()
                if (last != null && med.minHoursBetween > 0 &&
                    nowMillis - last.actionAt < med.minHoursBetween * 3_600_000L
                ) {
                    return RecordResult.TooSoon(toLocal(last.actionAt), med.minHoursBetween)
                }
                if (med.maxPerDay > 0 && recent.size >= med.maxPerDay) {
                    return RecordResult.MaxPerDayReached(recent.size)
                }
            }
        }

        // Se a toma prevista já tinha um registo (ex.: saltada), substitui-o.
        if (scheduledAt != null) {
            logs.findForScheduled(medicationId, toMillis(scheduledAt)).forEach { undoInternal(it) }
        }

        val doseUnits = units ?: pt.appmeds.medicacao.domain.ScheduleRules.unitsOn(med, (scheduledAt ?: now).date)
        val log = DoseLog(
            medicationId = medicationId,
            scheduledAt = scheduledAt?.let { toMillis(it) },
            actionAt = nowMillis,
            status = status,
            units = doseUnits,
        )
        val id = logs.insert(log)
        if (status == DoseStatus.TAKEN) {
            val fresh = meds.get(medicationId)!!
            meds.update(fresh.copy(stockUnits = (fresh.stockUnits - doseUnits).coerceAtLeast(0.0)))
        }
        scheduler.reschedule()
        return RecordResult.Recorded(log.copy(id = id))
    }

    /** Anula um registo e repõe o stock. */
    suspend fun undo(logId: Long) {
        val log = logs.get(logId) ?: return
        undoInternal(log)
        scheduler.reschedule()
    }

    private suspend fun undoInternal(log: DoseLog) {
        logs.delete(log)
        if (log.status == DoseStatus.TAKEN) {
            meds.get(log.medicationId)?.let { meds.update(it.copy(stockUnits = it.stockUnits + log.units)) }
        }
    }

    /**
     * Junta embalagens ao stock. Se [fromPrescription], desconta das embalagens por levantar da receita.
     */
    suspend fun addPacks(medicationId: Long, packs: Int, fromPrescription: Boolean) {
        val med = meds.get(medicationId) ?: return
        val perPack = if (med.unitsPerPack > 0) med.unitsPerPack else return
        meds.update(
            med.copy(
                stockUnits = med.stockUnits + packs * perPack,
                prescriptionPacksLeft = if (fromPrescription) (med.prescriptionPacksLeft - packs).coerceAtLeast(0)
                else med.prescriptionPacksLeft,
            ),
        )
        scheduler.reschedule()
    }

    suspend fun setStock(medicationId: Long, units: Double) {
        val med = meds.get(medicationId) ?: return
        meds.update(med.copy(stockUnits = units.coerceAtLeast(0.0)))
        scheduler.reschedule()
    }

    /** Regista uma receita nova: validade e número de embalagens. */
    suspend fun setPrescription(medicationId: Long, expiresText: String, packs: Int): Boolean {
        val med = meds.get(medicationId) ?: return false
        val date = StockRules.parseDate(expiresText) ?: return false
        meds.update(med.copy(prescriptionExpiresEpochDay = date.toEpochDays(), prescriptionPacksLeft = packs))
        scheduler.reschedule()
        return true
    }

    private fun LocalDateTime.minusHours(hours: Int): LocalDateTime =
        toInstant(timeZone()).minus(hours, DateTimeUnit.HOUR).toLocalDateTime(timeZone())
}
