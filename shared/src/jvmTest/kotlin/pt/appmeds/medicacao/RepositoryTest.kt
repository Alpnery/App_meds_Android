package pt.appmeds.medicacao

import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pt.appmeds.medicacao.data.DoseStatus
import pt.appmeds.medicacao.data.Medication
import pt.appmeds.medicacao.data.MedicationRepository
import pt.appmeds.medicacao.data.RecordResult
import pt.appmeds.medicacao.data.ScheduleType
import pt.appmeds.medicacao.data.createInMemoryDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Clock
import kotlin.time.Instant

class RepositoryTest {
    private val tz = TimeZone.of("Europe/Lisbon")
    private var nowLocal = LocalDateTime(2026, 12, 14, 8, 5)
    private val clock = object : Clock {
        override fun now(): Instant = nowLocal.toInstant(tz)
    }

    private fun repo() = MedicationRepository(createInMemoryDatabase(), clock = clock, timeZone = { tz })

    @Test
    fun blocksDuplicateDoseAndUpdatesStock() = runTest {
        val r = repo()
        val id = r.save(
            Medication(name = "A", startEpochDay = LocalDate(2026, 12, 1).toEpochDays(), stockUnits = 10.0, doseUnits = 1.0),
        )
        val eight = LocalDateTime(2026, 12, 14, 8, 0)
        assertIs<RecordResult.Recorded>(r.record(id, eight))
        assertEquals(9.0, r.medication(id)!!.stockUnits)

        nowLocal = LocalDateTime(2026, 12, 14, 9, 0)
        val dup = r.record(id, eight)
        assertIs<RecordResult.AlreadyTaken>(dup)
        assertEquals(LocalDateTime(2026, 12, 14, 8, 5), dup.at)
        assertEquals(9.0, r.medication(id)!!.stockUnits)

        // Anular repõe o stock.
        val log = r.logsSince(LocalDateTime(2026, 12, 14, 0, 0)).single()
        r.undo(log.id)
        assertEquals(10.0, r.medication(id)!!.stockUnits)

        // Saltar e depois tomar substitui o registo.
        r.record(id, eight, DoseStatus.SKIPPED)
        assertIs<RecordResult.Recorded>(r.record(id, eight))
        assertEquals(listOf(DoseStatus.TAKEN), r.logsSince(LocalDateTime(2026, 12, 14, 0, 0)).map { it.status })
    }

    @Test
    fun asNeededRespectsMinimumInterval() = runTest {
        val r = repo()
        val id = r.save(
            Medication(
                name = "SOS", scheduleType = ScheduleType.AS_NEEDED, startEpochDay = 0,
                stockUnits = 20.0, minHoursBetween = 6, maxPerDay = 3,
            ),
        )
        assertIs<RecordResult.Recorded>(r.record(id, null))
        nowLocal = LocalDateTime(2026, 12, 14, 10, 0)
        assertIs<RecordResult.TooSoon>(r.record(id, null))
        assertIs<RecordResult.Recorded>(r.record(id, null, force = true))
    }

    @Test
    fun addPacksFromPrescription() = runTest {
        val r = repo()
        val id = r.save(
            Medication(name = "B", startEpochDay = 0, stockUnits = 2.0, unitsPerPack = 28, prescriptionPacksLeft = 2),
        )
        r.addPacks(id, 1, fromPrescription = true)
        val m = r.medication(id)!!
        assertEquals(30.0, m.stockUnits)
        assertEquals(1, m.prescriptionPacksLeft)
    }
}
